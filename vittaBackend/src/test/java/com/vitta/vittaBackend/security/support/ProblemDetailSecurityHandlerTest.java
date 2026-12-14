package com.vitta.vittaBackend.security.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProblemDetailSecurityHandlerTest {

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();
    private final ProblemDetailSecurityHandler handler = new ProblemDetailSecurityHandler(objectMapper);

    @Test
    void deveResponder401EmProblemDetailQuandoNaoAutenticado() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/medicamentos/listar");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.commence(request, response, new InsufficientAuthenticationException("sem token"));

        assertEquals(401, response.getStatus());
        assertTrue(MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(MediaType.parseMediaType(response.getContentType())));
        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertEquals("Não autenticado", body.get("title").asText());
        assertEquals("/api/medicamentos/listar", body.get("instance").asText());
    }

    @Test
    void deveResponder403EmProblemDetailQuandoAcessoNegado() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/qualquer");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("negado"));

        assertEquals(403, response.getStatus());
        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertEquals("Você não tem permissão para fazer isso.", body.get("detail").asText());
    }
}
