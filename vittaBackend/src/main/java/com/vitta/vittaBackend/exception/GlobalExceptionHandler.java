package com.vitta.vittaBackend.exception;

import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ErrorLogService errorLogService;

    public GlobalExceptionHandler(ErrorLogService errorLogService) {
        this.errorLogService = errorLogService;
    }

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handleApiException(ApiException ex) {
        return ProblemDetails.of(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail handleEntityNotFound(EntityNotFoundException ex) {
        log.warn("[ERRO] - Entidade não encontrada | message={}", ex.getMessage());
        return ProblemDetails.of(HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException ex) {
        return ProblemDetails.of(HttpStatus.UNAUTHORIZED, "E-mail ou senha incorretos.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("[SEGURANCA] - Acesso negado | method={} path={}", request.getMethod(), request.getRequestURI());
        return ProblemDetails.of(HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("[ERRO] - Argumento inválido | message={}", ex.getMessage());
        return ProblemDetails.of(HttpStatus.BAD_REQUEST);
    }

    /**
     * Unicidade recusada pelo banco quando duas requisições simultâneas passam pela checagem do service:
     * mesma resposta que o service daria. Qualquer outra violação segue como 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex, HttpServletRequest request) {
        String constraint = ex.getCause() instanceof ConstraintViolationException cause ? cause.getConstraintName() : null;
        ProblemDetail problem = switch (constraint) {
            case "uk_users_email" ->
                    ProblemDetails.of(HttpStatus.CONFLICT, "Já existe uma conta com este e-mail.");
            case "uk_medications_user_active_name" ->
                    ProblemDetails.of(HttpStatus.CONFLICT, "Você já tem um medicamento com este nome.");
            case "uk_dose_logs_dose" ->
                    ProblemDetails.of(HttpStatus.UNPROCESSABLE_ENTITY, "Esta dose já foi marcada como tomada.");
            case null, default -> null;
        };
        if (problem == null) {
            return handleUnexpected(ex, request);
        }
        log.warn("[ERRO] - Registro repetido recusado pelo banco | constraint={}", constraint);
        return problem;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("[ERRO] - Erro inesperado | method={} path={}", request.getMethod(), request.getRequestURI(), ex);
        errorLogService.record(ErrorSource.REQUEST, ex);
        return ProblemDetails.of(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }

        ProblemDetail problem = ProblemDetails.of(status, "Alguns dados estão inválidos. Confira os campos e tente novamente.");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (ex instanceof MethodArgumentNotValidException) {
            return super.handleExceptionInternal(ex, body, headers, statusCode, request);
        }
        if (statusCode.is5xxServerError()) {
            HttpServletRequest servletRequest = ((ServletWebRequest) request).getRequest();
            log.error("[ERRO] - Erro interno tratado pelo Spring MVC | method={} path={}",
                    servletRequest.getMethod(), servletRequest.getRequestURI(), ex);
            errorLogService.record(ErrorSource.REQUEST, ex);
        } else {
            log.debug("[ERRO] - Requisição recusada pelo Spring MVC | status={} type={}",
                    statusCode.value(), ex.getClass().getSimpleName());
        }
        return super.handleExceptionInternal(ex, ProblemDetails.of(statusCode), headers, statusCode, request);
    }
}
