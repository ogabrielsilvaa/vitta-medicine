package com.vitta.vittaBackend.security.support;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProblemDetailSecurityHandlerTest {

    private final JsonMapper jsonMapper = JsonMapper.builder()
            .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class).build();
    private final ProblemDetailSecurityHandler handler = new ProblemDetailSecurityHandler(jsonMapper);

    @Test
    void deveResponder401EmProblemDetailQuandoNaoAutenticado() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/medicamentos/listar");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.commence(request, response, new InsufficientAuthenticationException("sem token"));

        assertEquals(401, response.getStatus());
        assertTrue(MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(MediaType.parseMediaType(response.getContentType())));
        JsonNode body = jsonMapper.readTree(response.getContentAsByteArray());
        assertEquals("Não autenticado", body.get("title").asString());
    }

    @Test
    void deveResponder403EmProblemDetailQuandoAcessoNegado() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/qualquer");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("negado"));

        assertEquals(403, response.getStatus());
        JsonNode body = jsonMapper.readTree(response.getContentAsByteArray());
        assertEquals("Você não tem permissão para fazer isso.", body.get("detail").asString());
    }
}
