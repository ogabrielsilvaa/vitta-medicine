package com.vitta.vittaBackend.errorlog.support;

import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Grava as exceções que escapam dos filtros (ex.: banco fora do ar no filtro JWT) e não passam pelo
 * {@code GlobalExceptionHandler}. Logo depois do {@code RequestIdFilter}, para ainda ter o {@code requestId} no MDC.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class ErrorLogFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ErrorLogFilter.class);

    private final ErrorLogService errorLogService;

    public ErrorLogFilter(ErrorLogService errorLogService) {
        this.errorLogService = errorLogService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException e) {
            log.error("[ERRO] - Erro fora do controller | method={} path={} type={}",
                    request.getMethod(), request.getRequestURI(), e.getClass().getSimpleName());
            errorLogService.record(ErrorSource.FILTER, e, request);
            throw e;
        }
    }
}
