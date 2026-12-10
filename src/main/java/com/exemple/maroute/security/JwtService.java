package com.exemple.maroute.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class JwtService {

    private static final Pattern SIGNED_JWT = Pattern.compile("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]{43}");

    private final SecretKey key;
    private final JwtParser parser;
    private final long expirationMs;

    public JwtService(JwtProperties properties) {
        key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        parser = Jwts.parser().verifyWith(key).requireIssuer("maroute").build();
        expirationMs = properties.expirationMs();
    }

    public String generateToken(AuthenticatedUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer("maroute")
                .subject(user.getId().toString())
                .claim("email", user.getUsername())
                .claim("role", user.getRole().name())
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public AccessIdentity parse(String token) {
        if (!SIGNED_JWT.matcher(token).matches()) {
            throw new JwtException("Format JWT invalide");
        }
        var signed = parser.parseSignedClaims(token);
        if (!Jwts.SIG.HS256.getId().equals(signed.getHeader().getAlgorithm())) {
            throw new JwtException("Algorithme de signature inattendu");
        }
        Claims claims = signed.getPayload();
        if (claims.getExpiration() == null || !claims.getExpiration().after(new Date())) {
            throw new JwtException("Expiration absente ou dépassée");
        }
        return new AccessIdentity(Long.valueOf(claims.getSubject()),
                claims.get("email", String.class), claims.get("role", String.class));
    }

    public record AccessIdentity(Long id, String email, String role) {
        public boolean matches(AuthenticatedUser user) {
            return user.isEnabled() && user.getId().equals(id)
                    && user.getUsername().equals(email) && user.getRole().name().equals(role);
        }
    }
}
