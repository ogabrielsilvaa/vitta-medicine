package com.vitta.vittaBackend.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.vitta.vittaBackend.security.JwtTokenService.AccessTokenClaims;
import com.vitta.vittaBackend.security.support.TokenProperties;
import com.vitta.vittaBackend.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenServiceTest {

    private static final String SECRET = "segredo-de-teste";
    private static final UUID SESSION_ID = UUID.fromString("7f8e9d0c-1b2a-4c3d-9e8f-0a1b2c3d4e5f");

    private JwtTokenService jwtTokenService;
    private User user;

    @BeforeEach
    void setUp() {
        jwtTokenService = new JwtTokenService(new TokenProperties(SECRET, Duration.ofMinutes(15), Duration.ofDays(60)));
        user = new User();
        user.setId(1);
        user.setEmail("joao@email.com");
    }

    @Test
    @DisplayName("Deve gerar token com o usuário e a sessão, sem o e-mail, e lê-los de volta")
    void shouldGenerateAndVerifyToken() {
        String token = jwtTokenService.generateToken(user, SESSION_ID);

        AccessTokenClaims claims = jwtTokenService.verify(token);

        assertEquals(1, claims.userId());
        assertEquals(SESSION_ID, claims.sessionId());
        assertFalse(new String(Base64.getUrlDecoder().decode(JWT.decode(token).getPayload()), StandardCharsets.UTF_8)
                .contains("joao@email.com"));
    }

    @Test
    @DisplayName("Deve usar o prazo configurado para o access token")
    void shouldUseConfiguredTtl() {
        String token = jwtTokenService.generateToken(user, SESSION_ID);

        var decoded = JWT.decode(token);
        assertEquals(Duration.ofMinutes(15),
                Duration.between(decoded.getIssuedAtAsInstant(), decoded.getExpiresAtAsInstant()));
    }

    @Test
    @DisplayName("Deve recusar token assinado com outro segredo")
    void shouldRejectTokenWithOtherSecret() {
        String token = JWT.create()
                .withIssuer("vitta-api")
                .withClaim("userId", 1)
                .withClaim("sid", SESSION_ID.toString())
                .sign(Algorithm.HMAC256("outro-segredo"));

        assertThrows(JWTVerificationException.class, () -> jwtTokenService.verify(token));
    }

    @Test
    @DisplayName("Deve recusar token expirado")
    void shouldRejectExpiredToken() {
        String token = JWT.create()
                .withIssuer("vitta-api")
                .withExpiresAt(Instant.now().minus(Duration.ofMinutes(1)))
                .withClaim("userId", 1)
                .withClaim("sid", SESSION_ID.toString())
                .sign(Algorithm.HMAC256(SECRET));

        assertThrows(JWTVerificationException.class, () -> jwtTokenService.verify(token));
    }

    @Test
    @DisplayName("Deve recusar token sem sessão (emitido antes do refresh token)")
    void shouldRejectTokenWithoutSession() {
        String token = JWT.create()
                .withIssuer("vitta-api")
                .withClaim("userId", 1)
                .sign(Algorithm.HMAC256(SECRET));

        assertThrows(JWTVerificationException.class, () -> jwtTokenService.verify(token));
    }

    @Test
    @DisplayName("Deve recusar token com sessão malformada")
    void shouldRejectMalformedSession() {
        String token = JWT.create()
                .withIssuer("vitta-api")
                .withClaim("userId", 1)
                .withClaim("sid", "nao-e-uuid")
                .sign(Algorithm.HMAC256(SECRET));

        assertThrows(JWTVerificationException.class, () -> jwtTokenService.verify(token));
    }
}
