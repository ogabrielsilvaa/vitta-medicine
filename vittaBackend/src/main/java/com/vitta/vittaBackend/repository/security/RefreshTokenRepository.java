package com.vitta.vittaBackend.repository.security;

import com.vitta.vittaBackend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Query("SELECT t FROM RefreshToken t JOIN FETCH t.user WHERE t.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashWithUser(@Param("tokenHash") String tokenHash);

    boolean existsBySessionIdAndUsedAtIsNullAndRevokedAtIsNullAndExpiresAtAfter(UUID sessionId, Instant now);

    /** Marca o token como usado só se ninguém o usou antes; devolve 0 se outra requisição chegou primeiro. */
    @Modifying
    @Query("UPDATE RefreshToken t SET t.usedAt = :now WHERE t.id = :id AND t.usedAt IS NULL")
    int markUsed(@Param("id") Long id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :now WHERE t.sessionId = :sessionId AND t.revokedAt IS NULL")
    int revokeSession(@Param("sessionId") UUID sessionId, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE RefreshToken t SET t.revokedAt = :now WHERE t.user.id = :userId AND t.revokedAt IS NULL")
    int revokeAllByUser(@Param("userId") Integer userId, @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE RefreshToken t SET t.revokedAt = :now
            WHERE t.user.id = :userId AND t.sessionId <> :keepSessionId AND t.revokedAt IS NULL
            """)
    int revokeAllByUserExceptSession(
            @Param("userId") Integer userId,
            @Param("keepSessionId") UUID keepSessionId,
            @Param("now") Instant now);

    @Modifying
    @Query("""
            DELETE FROM RefreshToken t
            WHERE t.user.id = :userId AND (t.expiresAt < :cutoff OR t.usedAt < :cutoff OR t.revokedAt < :cutoff)
            """)
    int deleteObsoleteByUser(@Param("userId") Integer userId, @Param("cutoff") Instant cutoff);
}
