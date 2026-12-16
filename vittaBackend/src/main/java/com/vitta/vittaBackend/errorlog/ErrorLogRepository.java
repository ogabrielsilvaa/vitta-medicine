package com.vitta.vittaBackend.errorlog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface ErrorLogRepository extends JpaRepository<ErrorLog, Long> {

    Optional<ErrorLog> findFirstByFingerprintAndLastOccurredAtGreaterThanEqualOrderByLastOccurredAtDesc(
            String fingerprint, Instant since);

    @Modifying
    @Query("DELETE FROM ErrorLog e WHERE e.lastOccurredAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
