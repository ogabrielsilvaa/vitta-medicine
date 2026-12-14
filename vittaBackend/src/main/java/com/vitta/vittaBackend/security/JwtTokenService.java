package com.vitta.vittaBackend.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.vitta.vittaBackend.security.support.TokenProperties;
import com.vitta.vittaBackend.user.User;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Access token JWT (HMAC256, emissor {@code vitta-api}) com o id do usuário e o id da sessão. */
@Service
public class JwtTokenService {

    private static final String ISSUER = "vitta-api";
    private static final String USER_ID_CLAIM = "userId";
    private static final String SESSION_ID_CLAIM = "sid";

    private final Algorithm algorithm;
    private final JWTVerifier verifier;
    private final Duration accessTtl;

    public JwtTokenService(TokenProperties tokenProperties) {
        this.algorithm = Algorithm.HMAC256(tokenProperties.secret());
        this.verifier = JWT.require(algorithm)
                .withIssuer(ISSUER)
                .withClaimPresence(USER_ID_CLAIM)
                .withClaimPresence(SESSION_ID_CLAIM)
                .build();
        this.accessTtl = tokenProperties.accessTtl();
    }

    public record AccessTokenClaims(Integer userId, UUID sessionId) {
    }

    public String generateToken(User user, UUID sessionId) {
        Instant now = Instant.now();
        return JWT.create()
                .withIssuer(ISSUER)
                .withIssuedAt(now)
                .withExpiresAt(now.plus(accessTtl))
                .withSubject(user.getEmail())
                .withClaim(USER_ID_CLAIM, user.getId())
                .withClaim(SESSION_ID_CLAIM, sessionId.toString())
                .sign(algorithm);
    }

    /** @throws JWTVerificationException se o token for inválido, estiver expirado ou não tiver as claims */
    public AccessTokenClaims verify(String token) {
        DecodedJWT jwt = verifier.verify(token);
        try {
            return new AccessTokenClaims(
                    jwt.getClaim(USER_ID_CLAIM).asInt(),
                    UUID.fromString(jwt.getClaim(SESSION_ID_CLAIM).asString()));
        } catch (RuntimeException e) {
            throw new JWTVerificationException("Claims do token inválidas.", e);
        }
    }
}
