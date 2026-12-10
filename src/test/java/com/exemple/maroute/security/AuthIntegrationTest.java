package com.exemple.maroute.security;

import com.exemple.maroute.MarouteIntegrationTest;
import com.exemple.maroute.dto.TokenResponse;
import com.exemple.maroute.entity.Utilisateur;
import com.exemple.maroute.enums.Role;
import com.exemple.maroute.repository.RefreshTokenRepository;
import com.exemple.maroute.repository.UtilisateurRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@MarouteIntegrationTest
class AuthIntegrationTest {

    private static final String LOGIN = """
            {"email":"test@maroute.ma","motDePasse":"secret-test"}
            """;
    private static final String LISTE = "/api/passagers";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UtilisateurRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired JdbcTemplate sql;
    @Autowired JwtProperties properties;
    private Utilisateur user;

    @BeforeEach
    void setUp() {
        user = users.save(new Utilisateur("test@maroute.ma", encoder.encode("secret-test"),
                Role.PASSAGER, null, null));
    }

    @AfterEach
    void tearDown() {
        sql.update("delete from refresh_token where utilisateur_id = ?", user.getId());
        users.deleteById(user.getId());
    }

    @Test
    void swaggerDeclareLeBearerEtBasicNeDonnePasAcces() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty());
        String basic = java.util.Base64.getEncoder().encodeToString(
                "test@maroute.ma:secret-test".getBytes(StandardCharsets.UTF_8));
        mvc.perform(get(LISTE).header("Authorization", "Basic " + basic)).andExpect(status().isUnauthorized());
    }

    @Test
    void unChangementDeRoleInvalideLeJwtPrecedent() throws Exception {
        TokenResponse tokens = login();
        user.setRole(Role.CONDUCTEUR);
        users.save(user);
        acceder(tokens.accessToken()).andExpect(status().isUnauthorized());
    }

    @Test
    void loginEmetUnJwtSigneEtNeStockeQueLEmpreinteDuRefresh() throws Exception {
        TokenResponse tokens = login();
        var key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(tokens.accessToken()).getPayload();
        assertThat(claims.getSubject()).isEqualTo(user.getId().toString());
        assertThat(claims.get("role")).isEqualTo("PASSAGER");
        assertThat(claims.get("email")).isEqualTo(user.getEmail());
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(900_000L);
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(tokens.refreshToken().getBytes(StandardCharsets.UTF_8)));
        assertThat(sql.queryForObject("select empreinte from refresh_token", String.class)).isEqualTo(digest);

        var result = acceder(tokens.accessToken()).andExpect(status().isOk()).andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();
        mvc.perform(get(LISTE)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejetteLesIdentifiantsIncorrectsEtLesTokensInvalidesOuExpires() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(LOGIN.replace("secret-test", "incorrect")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(401));

        TokenResponse tokens = login();
        String expired = Jwts.builder().issuer("maroute").subject(user.getId().toString())
                .claim("role", "PASSAGER").claim("email", user.getEmail())
                .expiration(Date.from(Instant.now().minusSeconds(30)))
                .signWith(Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8)))
                .compact();
        String jwt = tokens.accessToken();
        int signature = jwt.lastIndexOf('.') + 1;
        String invalid = jwt.substring(0, signature) + (jwt.charAt(signature) == 'A' ? 'B' : 'A')
                + jwt.substring(signature + 1);
        for (String token : new String[]{"", "invalide", expired, invalid, tokens.refreshToken()}) {
            acceder(token).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.timestamp").exists())
                    .andExpect(jsonPath("$.code").value(401))
                    .andExpect(jsonPath("$.type").value("UNAUTHORIZED"))
                    .andExpect(jsonPath("$.message").isNotEmpty())
                    .andExpect(jsonPath("$.chemin").value(LISTE));
        }
        refresh(jwt).andExpect(status().isUnauthorized());
        sql.update("update refresh_token set expiration = ? where utilisateur_id = ?",
                java.sql.Timestamp.from(Instant.now().minusSeconds(60)), user.getId());
        refresh(tokens.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    void rotationPuisLogoutInvalidentChaqueRefreshTokenConsomme() throws Exception {
        TokenResponse initial = login();
        TokenResponse nouveau = tokens(refresh(initial.refreshToken()));
        assertThat(nouveau.accessToken()).isNotEqualTo(initial.accessToken());
        assertThat(nouveau.refreshToken()).isNotEqualTo(initial.refreshToken());
        assertThat(refreshTokens.count()).isOne();
        refresh(initial.refreshToken()).andExpect(status().isUnauthorized());
        acceder(nouveau.accessToken()).andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").contentType(APPLICATION_JSON)
                        .content(body(nouveau.refreshToken())))
                .andExpect(status().isNoContent());
        assertThat(refreshTokens.count()).isZero();
        refresh(nouveau.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    void desactivationBloqueAccesLoginEtRefresh() throws Exception {
        TokenResponse tokens = login();
        user.setActif(false);
        users.save(user);
        acceder(tokens.accessToken()).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isUnauthorized());
        refresh(tokens.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    void unSeulRenouvellementSimultaneReussit() throws Exception {
        String token = login().refreshToken();
        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> appel = () -> {
                barrier.await(5, TimeUnit.SECONDS);
                return refresh(token).andReturn().getResponse().getStatus();
            };
            var a = pool.submit(appel);
            var b = pool.submit(appel);
            assertThat(java.util.List.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 401);
            assertThat(refreshTokens.count()).isOne();
        } finally {
            pool.shutdownNow();
        }
    }

    private TokenResponse login() throws Exception {
        var response = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(LOGIN));
        assertThat(response.andReturn().getRequest().getSession(false)).isNull();
        return tokens(response);
    }

    private TokenResponse tokens(ResultActions response) throws Exception {
        byte[] data = response.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        return json.readValue(data, TokenResponse.class);
    }

    private ResultActions acceder(String token) throws Exception {
        return mvc.perform(get(LISTE).header("Authorization", "Bearer " + token));
    }

    private ResultActions refresh(String token) throws Exception {
        return mvc.perform(post("/api/auth/refresh").contentType(APPLICATION_JSON).content(body(token)));
    }

    private String body(String token) {
        return "{\"refreshToken\":\"" + token + "\"}";
    }
}
