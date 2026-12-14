package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.dto.request.auth.LoginDTORequest;
import com.vitta.vittaBackend.dto.response.auth.AuthDTOResponse;
import com.vitta.vittaBackend.dto.response.user.UserDTOResponse;
import com.vitta.vittaBackend.entity.User;
import com.vitta.vittaBackend.exception.SessionExpiredException;
import com.vitta.vittaBackend.security.UserDetailsImpl;
import com.vitta.vittaBackend.service.security.JwtTokenService;
import com.vitta.vittaBackend.service.security.RefreshTokenService;
import com.vitta.vittaBackend.service.security.RefreshTokenService.Rotation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private UserService userService;

    @Mock
    private DoseRetentionService doseRetentionService;

    @InjectMocks
    private AuthService authService;

    private User user;
    private UserDTOResponse userResponse;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1);
        userResponse = new UserDTOResponse(1, "João", "11999999999", "joao@email.com", null);
    }

    @Test
    @DisplayName("Login deve autenticar com e-mail normalizado e abrir uma sessão com os dois tokens")
    void shouldLoginAndOpenSession() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new UserDetailsImpl(user));
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(refreshTokenService.issue(eq(user), any(UUID.class))).thenReturn("refresh-1");
        when(jwtTokenService.generateToken(eq(user), any(UUID.class))).thenReturn("access-1");
        when(userService.toResponse(user)).thenReturn(userResponse);

        AuthDTOResponse response = authService.login(new LoginDTORequest(" Joao@Email.com ", "senha1234"));

        assertEquals("access-1", response.accessToken());
        assertEquals("refresh-1", response.refreshToken());
        assertEquals(userResponse, response.user());
        verify(authenticationManager).authenticate(argThat(auth -> "joao@email.com".equals(auth.getPrincipal())));

        ArgumentCaptor<UUID> issuedSession = ArgumentCaptor.forClass(UUID.class);
        ArgumentCaptor<UUID> tokenSession = ArgumentCaptor.forClass(UUID.class);
        verify(refreshTokenService).issue(eq(user), issuedSession.capture());
        verify(jwtTokenService).generateToken(eq(user), tokenSession.capture());
        assertEquals(issuedSession.getValue(), tokenSession.getValue());
        verify(doseRetentionService).purgeExpired(1);
    }

    @Test
    @DisplayName("Falha na limpeza dos dados antigos não impede o login")
    void shouldLoginEvenIfRetentionFails() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new UserDetailsImpl(user));
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(authentication);
        when(refreshTokenService.issue(eq(user), any(UUID.class))).thenReturn("refresh-1");
        when(jwtTokenService.generateToken(eq(user), any(UUID.class))).thenReturn("access-1");
        doThrow(new IllegalStateException("banco fora")).when(doseRetentionService).purgeExpired(1);

        AuthDTOResponse response = authService.login(new LoginDTORequest("joao@email.com", "senha1234"));

        assertEquals("access-1", response.accessToken());
        assertEquals("refresh-1", response.refreshToken());
    }

    @Test
    @DisplayName("Credenciais inválidas não abrem sessão")
    void shouldNotOpenSessionWithBadCredentials() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("inválidas"));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginDTORequest("joao@email.com", "errada")));
        verifyNoInteractions(jwtTokenService, refreshTokenService, doseRetentionService);
    }

    @Test
    @DisplayName("Refresh deve devolver novo access token na mesma sessão e o novo refresh token")
    void shouldRefreshInSameSession() {
        UUID sessionId = UUID.randomUUID();
        when(refreshTokenService.rotate("refresh-1")).thenReturn(new Rotation(user, sessionId, "refresh-2"));
        when(jwtTokenService.generateToken(user, sessionId)).thenReturn("access-2");
        when(userService.toResponse(user)).thenReturn(userResponse);

        AuthDTOResponse response = authService.refresh("refresh-1");

        assertEquals("access-2", response.accessToken());
        assertEquals("refresh-2", response.refreshToken());
        assertEquals(userResponse, response.user());
        verify(doseRetentionService).purgeExpired(1);
    }

    @Test
    @DisplayName("Falha na limpeza dos dados antigos não impede a renovação (o token novo não se perde)")
    void shouldRefreshEvenIfRetentionFails() {
        UUID sessionId = UUID.randomUUID();
        when(refreshTokenService.rotate("refresh-1")).thenReturn(new Rotation(user, sessionId, "refresh-2"));
        when(jwtTokenService.generateToken(user, sessionId)).thenReturn("access-2");
        doThrow(new IllegalStateException("banco fora")).when(doseRetentionService).purgeExpired(1);

        AuthDTOResponse response = authService.refresh("refresh-1");

        assertEquals("access-2", response.accessToken());
        assertEquals("refresh-2", response.refreshToken());
    }

    @Test
    @DisplayName("Refresh com sessão expirada não gera access token nem limpa dados")
    void shouldNotGenerateAccessTokenWhenSessionExpired() {
        when(refreshTokenService.rotate("velho")).thenThrow(new SessionExpiredException());

        assertThrows(SessionExpiredException.class, () -> authService.refresh("velho"));
        verifyNoInteractions(jwtTokenService, doseRetentionService);
    }

    @Test
    @DisplayName("Logout deve encerrar a sessão do refresh token")
    void shouldRevokeSessionOnLogout() {
        authService.logout("refresh-1");

        verify(refreshTokenService).revokeSession("refresh-1");
    }
}
