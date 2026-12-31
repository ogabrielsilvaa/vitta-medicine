package com.vitta.vittaBackend.exception;

import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;
    private ErrorLogService errorLogService;

    @BeforeEach
    void setUp() {
        errorLogService = mock(ErrorLogService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new FakeController())
                .setControllerAdvice(new GlobalExceptionHandler(errorLogService))
                .build();
    }

    @Test
    void deveRetornar404ComMensagemDaExcecao() throws Exception {
        mockMvc.perform(get("/fake/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Não encontrado"))
                .andExpect(jsonPath("$.detail").value("Medicamento não encontrado."));
    }

    @Test
    void deveRetornar422ParaRegraDeNegocio() throws Exception {
        mockMvc.perform(get("/fake/business"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Esta dose já foi marcada como tomada."));
    }

    @Test
    void deveRetornar409ParaConflito() throws Exception {
        mockMvc.perform(get("/fake/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Já existe uma conta com este e-mail."));
    }

    @Test
    void deveRetornar401ParaCredenciaisInvalidas() throws Exception {
        mockMvc.perform(get("/fake/bad-credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha incorretos."));
    }

    @Test
    void deveRetornar400ComErrosPorCampoNaValidacao() throws Exception {
        mockMvc.perform(post("/fake/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.errors.nome").value("O nome é obrigatório."));
    }

    @Test
    void deveRetornar400EmPortuguesParaJsonMalFormado() throws Exception {
        mockMvc.perform(post("/fake/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{nome"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(ProblemDetails.defaultDetail(org.springframework.http.HttpStatus.BAD_REQUEST)));
    }

    @Test
    void deveRetornar413ParaArquivoGrandeDemais() throws Exception {
        mockMvc.perform(get("/fake/too-large"))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.detail").value("O arquivo enviado é grande demais."));
    }

    @Test
    void deveRetornar415ParaFormatoDeArquivoNaoAceito() throws Exception {
        mockMvc.perform(get("/fake/unsupported-file"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.detail").value("Envie uma imagem JPG ou PNG."));
    }

    @Test
    void deveRetornar500SemExporDetalhesTecnicos(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/fake/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado. Tente novamente em alguns instantes."))
                .andExpect(content().string(not(containsString("NullPointer"))));
        assertTrue(
                output.getOut().contains("[ERRO] - Erro inesperado | method=GET path=/fake/unexpected"));
        verify(errorLogService).record(eq(ErrorSource.REQUEST), any(NullPointerException.class));
    }

    @Test
    void deveRetornar500EGravarNoLogDeErroParaArgumentoInvalidoInterno() throws Exception {
        mockMvc.perform(get("/fake/illegal-argument"))
                .andExpect(status().isInternalServerError());
        verify(errorLogService).record(eq(ErrorSource.REQUEST), any(IllegalArgumentException.class));
    }

    @Test
    void deveRetornar500ParaViolacaoDoBancoNaoMapeada() throws Exception {
        mockMvc.perform(get("/fake/integrity"))
                .andExpect(status().isInternalServerError());
        verify(errorLogService).record(eq(ErrorSource.REQUEST), any(DataIntegrityViolationException.class));
    }

    @Test
    void deveGravarNoLogDeErroO5xxTratadoPeloSpringMvc() throws Exception {
        mockMvc.perform(get("/fake/timeout"))
                .andExpect(status().isServiceUnavailable());
        verify(errorLogService).record(eq(ErrorSource.REQUEST), any(AsyncRequestTimeoutException.class));
    }

    @Test
    void naoDeveGravarNoLogDeErroOsErros4xx() throws Exception {
        mockMvc.perform(get("/fake/not-found"));
        mockMvc.perform(get("/fake/business"));
        mockMvc.perform(get("/fake/bad-credentials"));
        mockMvc.perform(post("/fake/validation").contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"\"}"));
        mockMvc.perform(get("/fake/too-large"));
        verifyNoInteractions(errorLogService);
    }

    record FakeRequest(@NotBlank(message = "O nome é obrigatório.") String nome) {
    }

    @RestController
    static class FakeController {

        @GetMapping("/fake/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Medicamento não encontrado.");
        }

        @GetMapping("/fake/business")
        void business() {
            throw new BusinessRuleException("Esta dose já foi marcada como tomada.");
        }

        @GetMapping("/fake/conflict")
        void conflict() {
            throw new ConflictException("Já existe uma conta com este e-mail.");
        }

        @GetMapping("/fake/bad-credentials")
        void badCredentials() {
            throw new BadCredentialsException("Bad credentials");
        }

        @PostMapping("/fake/validation")
        void validation(@RequestBody @Valid FakeRequest request) {
        }

        @GetMapping("/fake/too-large")
        void tooLarge() {
            throw new MaxUploadSizeExceededException(1024);
        }

        @GetMapping("/fake/unsupported-file")
        void unsupportedFile() {
            throw new UnsupportedFileTypeException("Envie uma imagem JPG ou PNG.");
        }

        @GetMapping("/fake/timeout")
        void timeout() {
            throw new AsyncRequestTimeoutException();
        }

        @GetMapping("/fake/integrity")
        void integrity() {
            throw new DataIntegrityViolationException("violação interna");
        }

        @GetMapping("/fake/illegal-argument")
        void illegalArgument() {
            throw new IllegalArgumentException("argumento interno");
        }

        @GetMapping("/fake/unexpected")
        void unexpected() {
            throw new NullPointerException("NullPointer interno");
        }
    }
}
