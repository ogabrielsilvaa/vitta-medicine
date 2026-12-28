package com.vitta.vittaBackend.medicationcatalog;

import com.vitta.vittaBackend.auth.RefreshTokenService;
import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.security.JwtTokenService;
import com.vitta.vittaBackend.security.JwtTokenService.AccessTokenClaims;
import com.vitta.vittaBackend.security.SecurityConfiguration;
import com.vitta.vittaBackend.security.support.ProblemDetailSecurityHandler;
import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.UserRepository;
import com.vitta.vittaBackend.user.enums.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MedicationCatalogController.class)
@Import({SecurityConfiguration.class, ProblemDetailSecurityHandler.class, MedicationCatalogService.class})
class MedicationCatalogControllerTest {

    private static final String TOKEN = "token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtTokenService jwtTokenService;
    @MockitoBean
    private RefreshTokenService refreshTokenService;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private ErrorLogService errorLogService;

    private void givenLoggedUser() {
        User user = new User();
        user.setId(1);
        user.setStatus(UserStatus.ACTIVE);
        user.setRoles(new ArrayList<>());
        UUID sessionId = UUID.randomUUID();
        when(jwtTokenService.verify(TOKEN)).thenReturn(new AccessTokenClaims(1, sessionId));
        when(refreshTokenService.isSessionActive(sessionId)).thenReturn(true);
        when(userRepository.findById(1)).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("Deve exigir login")
    void shouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/medication-catalog").param("q", "losart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Deve devolver as sugestões ao usuário logado")
    void shouldReturnSuggestions() throws Exception {
        givenLoggedUser();

        mockMvc.perform(get("/api/medication-catalog").param("q", "losart")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Losartana Potássica"))
                .andExpect(jsonPath("$[0].activeIngredient").value("losartana potássica"));
    }

    @Test
    @DisplayName("Deve dar 400 sem o texto da busca")
    void shouldRejectMissingQuery() throws Exception {
        givenLoggedUser();

        mockMvc.perform(get("/api/medication-catalog").header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isBadRequest());
    }
}
