package com.vitta.vittaBackend.errorlog;

import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import com.vitta.vittaBackend.errorlog.support.StackTraceSanitizer;
import com.vitta.vittaBackend.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Grava os erros importantes na tabela {@code error_logs}, em transação própria (sobrevive ao rollback da requisição).
 * Nunca lança exceção: se a gravação falhar, fica só o aviso no log da API.
 */
@Service
public class ErrorLogService {

    private static final Logger log = LoggerFactory.getLogger(ErrorLogService.class);

    static final Duration GROUPING_WINDOW = Duration.ofHours(1);
    static final Duration RETENTION = Duration.ofDays(90);
    static final int MAX_PATH_LENGTH = 255;

    private final ErrorLogRepository errorLogRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public ErrorLogService(ErrorLogRepository errorLogRepository, PlatformTransactionManager transactionManager, Clock clock) {
        this.errorLogRepository = errorLogRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    /** Método e rota vêm da requisição atual, se houver. */
    public void record(ErrorSource source, Throwable error) {
        record(source, error, currentRequest());
    }

    /**
     * Mesma falha (mesma {@code fingerprint}) dentro de {@link #GROUPING_WINDOW} só incrementa a linha existente;
     * ao criar uma linha nova, apaga as que passaram de {@link #RETENTION}.
     */
    public void record(ErrorSource source, Throwable error, @Nullable HttpServletRequest request) {
        try {
            Instant now = clock.instant();
            ErrorLog entry = newEntry(source, error, request, now);
            transactionTemplate.executeWithoutResult(status -> save(entry, now));
        } catch (RuntimeException e) {
            log.warn("[ERRO] - Falha ao gravar o log de erro | source={} errorType={} reason={}",
                    source, error.getClass().getSimpleName(), e.getClass().getSimpleName());
        }
    }

    private void save(ErrorLog entry, Instant now) {
        Optional<ErrorLog> recent = errorLogRepository
                .findFirstByFingerprintAndLastOccurredAtGreaterThanEqualOrderByLastOccurredAtDesc(
                        entry.getFingerprint(), now.minus(GROUPING_WINDOW));
        if (recent.isPresent()) {
            recent.get().registerOccurrence(now);
            errorLogRepository.save(recent.get());
            return;
        }
        int purged = errorLogRepository.deleteOlderThan(now.minus(RETENTION));
        if (purged > 0) {
            log.info("[ERRO] - Logs de erro com mais de 90 dias apagados | errorLogs={}", purged);
        }
        errorLogRepository.save(entry);
    }

    private ErrorLog newEntry(ErrorSource source, Throwable error, @Nullable HttpServletRequest request, Instant now) {
        ErrorLog entry = new ErrorLog();
        entry.setOccurredAt(now);
        entry.setLastOccurredAt(now);
        entry.setOccurrences(1);
        entry.setLevel(source.getLevel());
        entry.setSource(source);
        entry.setErrorType(error.getClass().getName());
        entry.setRootCauseType(StackTraceSanitizer.rootCauseType(error));
        entry.setStackTrace(StackTraceSanitizer.sanitize(error));
        entry.setFingerprint(StackTraceSanitizer.fingerprint(source, error));
        entry.setRequestId(MDC.get(RequestIdFilter.MDC_REQUEST_ID));
        entry.setUserId(parseUserId(MDC.get(RequestIdFilter.MDC_USER_ID)));
        if (request != null) {
            entry.setHttpMethod(request.getMethod());
            entry.setPath(truncate(request.getRequestURI()));
        }
        return entry;
    }

    @Nullable
    private static HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    @Nullable
    private static Integer parseUserId(@Nullable String userId) {
        if (userId == null) {
            return null;
        }
        try {
            return Integer.valueOf(userId);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable
    private static String truncate(@Nullable String path) {
        if (path == null || path.length() <= MAX_PATH_LENGTH) {
            return path;
        }
        return path.substring(0, MAX_PATH_LENGTH);
    }
}
