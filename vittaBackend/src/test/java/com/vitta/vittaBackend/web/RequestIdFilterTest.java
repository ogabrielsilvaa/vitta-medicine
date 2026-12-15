package com.vitta.vittaBackend.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(OutputCaptureExtension.class)
class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    @DisplayName("Deve gerar um requestId, deixá-lo no MDC durante a requisição e devolvê-lo no header")
    void shouldExposeRequestIdInMdcAndHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/doses");
        request.addHeader(RequestIdFilter.HEADER, "enviado-pelo-cliente");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenInChain = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seenInChain.set(MDC.get(RequestIdFilter.MDC_REQUEST_ID)));

        String header = response.getHeader(RequestIdFilter.HEADER);
        assertDoesNotThrow(() -> UUID.fromString(header));
        assertEquals(header, seenInChain.get());
    }

    @Test
    @DisplayName("Deve limpar o requestId e o userId do MDC no fim, mesmo com erro")
    void shouldClearMdcAfterRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/doses");
        FilterChain failingChain = (req, res) -> {
            MDC.put(RequestIdFilter.MDC_USER_ID, "1");
            throw new IllegalStateException("falha");
        };

        assertThrows(IllegalStateException.class,
                () -> filter.doFilter(request, new MockHttpServletResponse(), failingChain));
        assertNull(MDC.get(RequestIdFilter.MDC_REQUEST_ID));
        assertNull(MDC.get(RequestIdFilter.MDC_USER_ID));
    }

    @Test
    @DisplayName("Deve registrar método, rota sem a query e status nas rotas da API")
    void shouldLogApiAccess(CapturedOutput output) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/doses/5/take");
        request.setQueryString("from=2026-12-01");

        filter.doFilter(request, new MockHttpServletResponse(),
                (req, res) -> ((HttpServletResponse) res).setStatus(422));

        assertTrue(output.getOut().contains(
                "[REQUISICAO] - Requisição concluída | method=POST path=/api/doses/5/take status=422"));
        assertFalse(output.getOut().contains("from=2026-12-01"));
    }

    @Test
    @DisplayName("Não deve registrar acesso fora das rotas da API")
    void shouldNotLogNonApiAccess(CapturedOutput output) throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/swagger-ui/index.html"), new MockHttpServletResponse(),
                (req, res) -> { });

        assertFalse(output.getOut().contains("[REQUISICAO]"));
    }
}
