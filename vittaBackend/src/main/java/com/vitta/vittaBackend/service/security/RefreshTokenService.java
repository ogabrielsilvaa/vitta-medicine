package com.vitta.vittaBackend.service.security;

import com.vitta.vittaBackend.config.TokenProperties;
import com.vitta.vittaBackend.entity.RefreshToken;
import com.vitta.vittaBackend.entity.User;
import com.vitta.vittaBackend.enums.UserStatus;
import com.vitta.vittaBackend.exception.SessionExpiredException;
import com.vitta.vittaBackend.repository.security.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Sessões de login guardadas como refresh tokens opacos (só o hash vai para o banco), com rotação a cada uso.
 * Reusar um token já trocado é tratado como roubo e encerra todas as sessões do usuário.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    /** Quanto tempo tokens vencidos, usados ou revogados ficam no banco; os usados servem à detecção de reuso. */
    private static final Duration RETENTION = Duration.ofDays(7);

    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration refreshTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, TokenProperties tokenProperties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTtl = tokenProperties.refreshTtl();
    }

    /** Resultado de uma renovação: o dono, a sessão e o novo refresh token (em texto, só existe nesta resposta). */
    public record Rotation(User user, UUID sessionId, String refreshToken) {
    }

    /**
     * Cria um refresh token na sessão e devolve o token em texto. Antes, apaga os tokens do mesmo usuário
     * vencidos, usados ou revogados há mais de 7 dias: a limpeza acontece no login e na renovação, sem job.
     */
    @Transactional
    public String issue(User user, UUID sessionId) {
        Instant now = Instant.now();
        refreshTokenRepository.deleteObsoleteByUser(user.getId(), now.minus(RETENTION));

        String rawToken = generateRawToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setSessionId(sessionId);
        refreshToken.setTokenHash(hash(rawToken));
        refreshToken.setCreatedAt(now);
        refreshToken.setExpiresAt(now.plus(refreshTtl));
        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    /**
     * Troca o refresh token por um novo na mesma sessão. Token já usado (inclusive por duas renovações ao mesmo
     * tempo) revoga todas as sessões do usuário; a revogação é mantida mesmo com a exceção.
     *
     * @throws SessionExpiredException se o token não existir, já tiver sido usado, estiver revogado ou vencido,
     *                                 ou se a conta não estiver ativa
     */
    @Transactional(noRollbackFor = SessionExpiredException.class)
    public Rotation rotate(String rawToken) {
        RefreshToken current = refreshTokenRepository.findByTokenHashWithUser(hash(rawToken))
                .orElseThrow(SessionExpiredException::new);
        Instant now = Instant.now();
        User user = current.getUser();

        if (current.getUsedAt() != null) {
            revokeAfterReuse(user, now);
        }
        if (current.getRevokedAt() != null
                || !current.getExpiresAt().isAfter(now)
                || user.getStatus() != UserStatus.ACTIVE) {
            throw new SessionExpiredException();
        }
        if (refreshTokenRepository.markUsed(current.getId(), now) == 0) {
            revokeAfterReuse(user, now);
        }

        String newToken = issue(user, current.getSessionId());
        return new Rotation(user, current.getSessionId(), newToken);
    }

    /** Encerra a sessão do token (logout). Token desconhecido é ignorado. */
    @Transactional
    public void revokeSession(String rawToken) {
        refreshTokenRepository.findByTokenHashWithUser(hash(rawToken))
                .ifPresent(token -> refreshTokenRepository.revokeSession(token.getSessionId(), Instant.now()));
    }

    @Transactional
    public void revokeAll(Integer userId) {
        refreshTokenRepository.revokeAllByUser(userId, Instant.now());
    }

    @Transactional
    public void revokeAllExcept(Integer userId, UUID keepSessionId) {
        refreshTokenRepository.revokeAllByUserExceptSession(userId, keepSessionId, Instant.now());
    }

    /** Usado pelo filtro JWT: o access token só vale enquanto a sessão dele não foi encerrada. */
    public boolean isSessionActive(UUID sessionId) {
        return refreshTokenRepository
                .existsBySessionIdAndUsedAtIsNullAndRevokedAtIsNullAndExpiresAtAfter(sessionId, Instant.now());
    }

    private void revokeAfterReuse(User user, Instant now) {
        log.warn("Refresh token reusado para o usuário {}: todas as sessões foram encerradas", user.getId());
        refreshTokenRepository.revokeAllByUser(user.getId(), now);
        throw new SessionExpiredException();
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
