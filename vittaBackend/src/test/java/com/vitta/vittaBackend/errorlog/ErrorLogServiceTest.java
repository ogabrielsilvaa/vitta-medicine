package com.vitta.vittaBackend.errorlog;

import com.vitta.vittaBackend.errorlog.enums.ErrorLevel;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import com.vitta.vittaBackend.shared.TestClock;
import com.vitta.vittaBackend.web.RequestIdFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class ErrorLogServiceTest {

    private static final Instant NOW = TestClock.CLOCK.instant();

    private ErrorLogRepository errorLogRepository;
    private ErrorLogService errorLogService;

    @BeforeEach
    void setUp() {
        errorLogRepository = mock(ErrorLogRepository.class);
        errorLogService = new ErrorLogService(errorLogRepository, mock(PlatformTransactionManager.class), TestClock.CLOCK);
        when(errorLogRepository.findFirstByFingerprintAndLastOccurredAtGreaterThanEqualOrderByLastOccurredAtDesc(anyString(), any()))
                .thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Grava a falha com o requestId e o userId do MDC e o método e a rota da requisição atual")
    void shouldRecordWithRequestContext() {
        MDC.put(RequestIdFilter.MDC_REQUEST_ID, "req-1");
        MDC.put(RequestIdFilter.MDC_USER_ID, "7");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/treatments");
        request.setQueryString("nome=Losartana");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        errorLogService.record(ErrorSource.REQUEST, new IllegalStateException("detalhe", new RuntimeException()));

        ErrorLog saved = captureSaved();
        assertEquals(NOW, saved.getOccurredAt());
        assertEquals(NOW, saved.getLastOccurredAt());
        assertEquals(1, saved.getOccurrences());
        assertEquals(ErrorLevel.ERROR, saved.getLevel());
        assertEquals(ErrorSource.REQUEST, saved.getSource());
        assertEquals("java.lang.IllegalStateException", saved.getErrorType());
        assertEquals("java.lang.RuntimeException", saved.getRootCauseType());
        assertEquals(64, saved.getFingerprint().length());
        assertEquals("req-1", saved.getRequestId());
        assertEquals(7, saved.getUserId());
        assertEquals("POST", saved.getHttpMethod());
        assertEquals("/api/treatments", saved.getPath());
        assertTrue(saved.getStackTrace().startsWith("java.lang.IllegalStateException\n"));
    }

    @Test
    @DisplayName("Falha tolerada é gravada como aviso; fora de uma requisição, sem método, rota nem usuário")
    void shouldRecordToleratedFailureWithoutRequest() {
        errorLogService.record(ErrorSource.RETENTION, new IllegalStateException());

        ErrorLog saved = captureSaved();
        assertEquals(ErrorLevel.WARN, saved.getLevel());
        assertNull(saved.getHttpMethod());
        assertNull(saved.getPath());
        assertNull(saved.getUserId());
        assertNull(saved.getRequestId());
    }

    @Test
    @DisplayName("Ao criar uma linha nova, apaga as que passaram de 90 dias")
    void shouldPurgeOldEntriesWhenInserting() {
        errorLogService.record(ErrorSource.REQUEST, new IllegalStateException());

        verify(errorLogRepository).deleteOlderThan(NOW.minus(ErrorLogService.RETENTION));
    }

    @Test
    @DisplayName("A mesma falha dentro de 1 hora só incrementa a linha existente")
    void shouldGroupRepeatedFailure() {
        ErrorLog existing = new ErrorLog();
        existing.setOccurrences(3);
        existing.setLastOccurredAt(NOW.minusSeconds(600));
        when(errorLogRepository.findFirstByFingerprintAndLastOccurredAtGreaterThanEqualOrderByLastOccurredAtDesc(
                anyString(), eq(NOW.minus(ErrorLogService.GROUPING_WINDOW))))
                .thenReturn(Optional.of(existing));

        errorLogService.record(ErrorSource.REQUEST, new IllegalStateException());

        assertEquals(4, existing.getOccurrences());
        assertEquals(NOW, existing.getLastOccurredAt());
        verify(errorLogRepository).save(existing);
        verify(errorLogRepository, never()).deleteOlderThan(any());
    }

    @Test
    @DisplayName("Corta a rota longa no tamanho da coluna")
    void shouldTruncateLongPath() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/" + "x".repeat(400));

        errorLogService.record(ErrorSource.FILTER, new IllegalStateException(), request);

        assertEquals(ErrorLogService.MAX_PATH_LENGTH, captureSaved().getPath().length());
    }

    @Test
    @DisplayName("Falha ao gravar não lança exceção e só gera aviso no log da API")
    void shouldNotThrowWhenSaveFails(CapturedOutput output) {
        when(errorLogRepository.save(any())).thenThrow(new IllegalStateException("banco fora"));

        assertDoesNotThrow(() -> errorLogService.record(ErrorSource.REQUEST, new NullPointerException()));

        assertTrue(output.getOut().contains("WARN"));
        assertTrue(output.getOut().contains(
                "[ERRO] - Falha ao gravar o log de erro | source=REQUEST errorType=NullPointerException reason=IllegalStateException"));
    }

    private ErrorLog captureSaved() {
        ArgumentCaptor<ErrorLog> captor = ArgumentCaptor.forClass(ErrorLog.class);
        verify(errorLogRepository).save(captor.capture());
        return captor.getValue();
    }
}
