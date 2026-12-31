package com.vitta.vittaBackend.errorlog;

import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Grava de verdade no Postgres local (docker compose). O relógio fica em 2000 para os registros do teste não se
 * misturarem com os do banco dev; ao fim, só eles são apagados.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ErrorLogService.class, ErrorLogServiceIntegrationTest.FixedClock.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ErrorLogServiceIntegrationTest {

    private static final Instant NOW = Instant.parse("2000-01-01T12:00:00Z");
    private static final Instant TEST_DATA_LIMIT = Instant.parse("2001-01-01T00:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private ErrorLogService errorLogService;

    @Autowired
    private ErrorLogRepository errorLogRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    @AfterEach
    void deleteTestData() {
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> errorLogRepository.deleteOlderThan(TEST_DATA_LIMIT));
    }

    @Test
    @DisplayName("O registro sobrevive ao rollback da transação da requisição que falhou")
    void shouldSurviveOuterRollback() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            errorLogService.record(ErrorSource.REQUEST, failure());
            status.setRollbackOnly();
        });

        assertEquals(1, testEntries().size());
    }

    @Test
    @DisplayName("A mesma falha repetida vira uma linha só, com a contagem")
    void shouldGroupInDatabase() {
        errorLogService.record(ErrorSource.REQUEST, failure());
        errorLogService.record(ErrorSource.REQUEST, failure());
        errorLogService.record(ErrorSource.FILTER, failure());

        List<ErrorLog> entries = testEntries();
        assertEquals(2, entries.size());
        assertEquals(2, entries.stream().filter(e -> e.getSource() == ErrorSource.REQUEST).findFirst().orElseThrow().getOccurrences());
    }

    @Test
    @DisplayName("Uma linha nova apaga as que passaram de 90 dias e mantém as recentes")
    void shouldPurgeExpiredEntries() {
        saveEntry(NOW.minus(Duration.ofDays(91)), "a".repeat(64));
        saveEntry(NOW.minus(Duration.ofDays(89)), "b".repeat(64));

        errorLogService.record(ErrorSource.REQUEST, failure());

        List<ErrorLog> entries = testEntries();
        assertEquals(2, entries.size());
        assertEquals(0, entries.stream().filter(e -> e.getFingerprint().equals("a".repeat(64))).count());
    }

    private void saveEntry(Instant lastOccurredAt, String fingerprint) {
        ErrorLog entry = new ErrorLog();
        entry.setOccurredAt(lastOccurredAt);
        entry.setLastOccurredAt(lastOccurredAt);
        entry.setOccurrences(1);
        entry.setLevel(ErrorSource.REQUEST.getLevel());
        entry.setSource(ErrorSource.REQUEST);
        entry.setErrorType("java.lang.IllegalStateException");
        entry.setRootCauseType("java.lang.IllegalStateException");
        entry.setStackTrace("java.lang.IllegalStateException");
        entry.setFingerprint(fingerprint);
        errorLogRepository.save(entry);
    }

    private List<ErrorLog> testEntries() {
        return errorLogRepository.findAll().stream()
                .filter(e -> e.getLastOccurredAt().isBefore(TEST_DATA_LIMIT))
                .toList();
    }

    private static RuntimeException failure() {
        return new IllegalStateException("falha de teste");
    }
}
