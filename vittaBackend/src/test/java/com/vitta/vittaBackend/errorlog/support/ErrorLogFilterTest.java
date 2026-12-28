package com.vitta.vittaBackend.errorlog.support;

import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ErrorLogFilterTest {

    private final ErrorLogService errorLogService = mock(ErrorLogService.class);
    private final ErrorLogFilter filter = new ErrorLogFilter(errorLogService);

    @Test
    @DisplayName("Exceção que escapa dos filtros (ex.: banco fora no filtro JWT) é gravada e lançada de novo, sem mudar a resposta")
    void shouldRecordAndRethrow() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/doses");
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("banco fora");
        FilterChain failingChain = (req, res) -> {
            throw failure;
        };

        DataAccessResourceFailureException thrown = assertThrows(DataAccessResourceFailureException.class,
                () -> filter.doFilter(request, new MockHttpServletResponse(), failingChain));

        assertSame(failure, thrown);
        verify(errorLogService).record(ErrorSource.FILTER, failure, request);
    }

    @Test
    @DisplayName("Requisição sem exceção não grava nada")
    void shouldNotRecordWithoutError() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/api/doses"), new MockHttpServletResponse(), (req, res) -> {
        });

        verifyNoInteractions(errorLogService);
    }
}
