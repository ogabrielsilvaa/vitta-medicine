package com.vitta.vittaBackend.errorlog;

import com.vitta.vittaBackend.errorlog.enums.ErrorLevel;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Erro importante guardado no banco para não se perder com o log da API. Nunca guarda a mensagem da exceção,
 * corpo da requisição ou dado pessoal; erros repetidos viram uma linha só ({@code occurrences}).
 */
@Entity
@Table(name = "error_logs", indexes = {
        @Index(name = "idx_error_logs_last_occurred_at", columnList = "last_occurred_at"),
        @Index(name = "idx_error_logs_fingerprint", columnList = "fingerprint, last_occurred_at")
})
public class ErrorLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "last_occurred_at", nullable = false)
    private Instant lastOccurredAt;

    @Column(name = "occurrences", nullable = false)
    private int occurrences;

    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false, length = 10)
    private ErrorLevel level;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private ErrorSource source;

    @Column(name = "error_type", nullable = false)
    private String errorType;

    @Column(name = "root_cause_type", nullable = false)
    private String rootCauseType;

    /** Só tipos e linhas de código, sem as mensagens das exceções. */
    @Column(name = "stack_trace", nullable = false, length = 4000)
    private String stackTrace;

    @Column(name = "fingerprint", nullable = false, length = 64)
    private String fingerprint;

    @Column(name = "request_id", length = 36)
    private String requestId;

    @Column(name = "http_method", length = 10)
    private String httpMethod;

    @Column(name = "path")
    private String path;

    /** Sem chave estrangeira: o registro não depende da conta. */
    @Column(name = "user_id")
    private Integer userId;

    public void registerOccurrence(Instant now) {
        occurrences++;
        lastOccurredAt = now;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }

    public Instant getLastOccurredAt() {
        return lastOccurredAt;
    }

    public void setLastOccurredAt(Instant lastOccurredAt) {
        this.lastOccurredAt = lastOccurredAt;
    }

    public int getOccurrences() {
        return occurrences;
    }

    public void setOccurrences(int occurrences) {
        this.occurrences = occurrences;
    }

    public ErrorLevel getLevel() {
        return level;
    }

    public void setLevel(ErrorLevel level) {
        this.level = level;
    }

    public ErrorSource getSource() {
        return source;
    }

    public void setSource(ErrorSource source) {
        this.source = source;
    }

    public String getErrorType() {
        return errorType;
    }

    public void setErrorType(String errorType) {
        this.errorType = errorType;
    }

    public String getRootCauseType() {
        return rootCauseType;
    }

    public void setRootCauseType(String rootCauseType) {
        this.rootCauseType = rootCauseType;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public void setStackTrace(String stackTrace) {
        this.stackTrace = stackTrace;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = fingerprint;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getHttpMethod() {
        return httpMethod;
    }

    public void setHttpMethod(String httpMethod) {
        this.httpMethod = httpMethod;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }
}
