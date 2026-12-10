package com.exemple.maroute.service;

import com.exemple.maroute.dto.LoginRequest;
import com.exemple.maroute.dto.TokenResponse;
import com.exemple.maroute.entity.RefreshToken;
import com.exemple.maroute.repository.RefreshTokenRepository;
import com.exemple.maroute.repository.UtilisateurRepository;
import com.exemple.maroute.security.AuthenticatedUser;
import com.exemple.maroute.security.JwtProperties;
import com.exemple.maroute.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@Transactional
public class AuthService {

    private final SecureRandom random = new SecureRandom();
    private final AuthenticationManager authenticationManager;
    private final UtilisateurRepository utilisateurs;
    private final RefreshTokenRepository refreshTokens;
    private final JwtService jwtService;
    private final JwtProperties properties;

    public AuthService(AuthenticationManager authenticationManager, UtilisateurRepository utilisateurs,
                       RefreshTokenRepository refreshTokens, JwtService jwtService, JwtProperties properties) {
        this.authenticationManager = authenticationManager;
        this.utilisateurs = utilisateurs;
        this.refreshTokens = refreshTokens;
        this.jwtService = jwtService;
        this.properties = properties;
    }

    public TokenResponse login(LoginRequest request) {
        // BCrypt ne distingue pas les mots de passe au-delà des 72 premiers octets.
        if (request.motDePasse().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Identifiants invalides");
        }
        var credentials = UsernamePasswordAuthenticationToken.unauthenticated(
                request.email(), request.motDePasse());
        var authentication = authenticationManager.authenticate(credentials);
        return issueTokens((AuthenticatedUser) authentication.getPrincipal());
    }

    public TokenResponse refresh(String rawToken) {
        RefreshToken token = consume(rawToken);
        AuthenticatedUser user = new AuthenticatedUser(token.getUtilisateur());
        if (!user.isEnabled()) {
            throw new BadCredentialsException("Compte désactivé");
        }
        return issueTokens(user);
    }

    public void logout(String rawToken) {
        consume(rawToken);
    }

    private RefreshToken consume(String rawToken) {
        RefreshToken token = refreshTokens.findByEmpreinte(hash(rawToken))
                .filter(t -> !t.isExpired())
                .orElseThrow(() -> new BadCredentialsException("Refresh token invalide"));
        refreshTokens.delete(token);
        return token;
    }

    private TokenResponse issueTokens(AuthenticatedUser user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(utilisateurs.getReferenceById(user.getId()),
                hash(rawToken), Instant.now().plusMillis(properties.refreshExpirationMs())));
        return new TokenResponse(jwtService.generateToken(user), rawToken);
    }

    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
