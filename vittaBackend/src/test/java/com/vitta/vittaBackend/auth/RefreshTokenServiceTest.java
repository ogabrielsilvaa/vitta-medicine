package com.vitta.vittaBackend.auth;

import com.vitta.vittaBackend.auth.RefreshTokenService.Rotation;
import com.vitta.vittaBackend.exception.SessionExpiredException;
import com.vitta.vittaBackend.security.support.TokenProperties;
import com.vitta.vittaBackend.shared.Sha256;
import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class RefreshTokenServiceTest {

    private static final Duration REFRESH_TTL = Duration.ofDays(60);
    private static final UUID SESSION_ID = UUID.fromString("7f8e9d0c-1b2a-4c3d-9e8f-0a1b2c3d4e5f");

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService refreshTokenService;
    private User user;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(refreshTokenRepository,
                new TokenProperties("segredo", Duration.ofDays(30), REFRESH_TTL));
        user = new User();
        user.setId(1);
        user.setStatus(UserStatus.ACTIVE);
    }

    private RefreshToken storedToken(String rawToken) {
        RefreshToken token = new RefreshToken();
        token.setId(10L);
        token.setUser(user);
        token.setSessionId(SESSION_ID);
        token.setTokenHash(Sha256.hex(rawToken));
        token.setCreatedAt(Instant.now().minus(Duration.ofDays(1)));
        token.setExpiresAt(Instant.now().plus(Duration.ofDays(59)));
        when(refreshTokenRepository.findByTokenHashWithUser(token.getTokenHash())).thenReturn(Optional.of(token));
        return token;
    }

    @Test
    @DisplayName("Deve guardar só o hash do token, com o prazo configurado")
    void shouldIssueTokenStoringOnlyHash() {
        String rawToken = refreshTokenService.issue(user, SESSION_ID);

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        RefreshToken token = saved.getValue();
        assertNotEquals(rawToken, token.getTokenHash());
        assertEquals(Sha256.hex(rawToken), token.getTokenHash());
        assertEquals(64, token.getTokenHash().length());
        assertEquals(SESSION_ID, token.getSessionId());
        assertEquals(user, token.getUser());
        assertEquals(REFRESH_TTL, Duration.between(token.getCreatedAt(), token.getExpiresAt()));
        assertNull(token.getUsedAt());
        assertNull(token.getRevokedAt());
    }

    @Test
    @DisplayName("Cada token emitido deve ser diferente")
    void shouldIssueUniqueTokens() {
        assertNotEquals(refreshTokenService.issue(user, SESSION_ID), refreshTokenService.issue(user, SESSION_ID));
    }

    @Test
    @DisplayName("Deve trocar o token por um novo na mesma sessão e marcar o antigo como usado")
    void shouldRotateInSameSession() {
        RefreshToken current = storedToken("refresh-1");
        when(refreshTokenRepository.markUsed(eq(current.getId()), any(Instant.class))).thenReturn(1);

        Rotation rotation = refreshTokenService.rotate("refresh-1");

        assertEquals(user, rotation.user());
        assertEquals(SESSION_ID, rotation.sessionId());
        assertNotEquals("refresh-1", rotation.refreshToken());
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertEquals(SESSION_ID, saved.getValue().getSessionId());
        assertEquals(Sha256.hex(rotation.refreshToken()), saved.getValue().getTokenHash());
        verify(refreshTokenRepository, never()).revokeAllByUser(any(), any());
    }

    @Test
    @DisplayName("Token desconhecido deve dar sessão expirada")
    void shouldRejectUnknownToken() {
        when(refreshTokenRepository.findByTokenHashWithUser(any())).thenReturn(Optional.empty());

        assertThrows(SessionExpiredException.class, () -> refreshTokenService.rotate("inventado"));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Reuso de token já trocado deve encerrar todas as sessões do usuário e gerar aviso")
    void shouldRevokeAllSessionsOnReuse(CapturedOutput output) {
        RefreshToken current = storedToken("refresh-1");
        current.setUsedAt(Instant.now().minus(Duration.ofMinutes(5)));
        when(refreshTokenRepository.revokeAllByUser(eq(1), any(Instant.class))).thenReturn(3);

        assertThrows(SessionExpiredException.class, () -> refreshTokenService.rotate("refresh-1"));
        verify(refreshTokenRepository).revokeAllByUser(eq(1), any(Instant.class));
        verify(refreshTokenRepository, never()).markUsed(any(), any());
        verify(refreshTokenRepository, never()).save(any());
        assertTrue(output.getOut().contains("WARN"));
        assertTrue(output.getOut().contains("[AUTENTICACAO] - Refresh token reusado, todas as sessões encerradas | userId=1 tokensRevoked=3"));
    }

    @Test
    @DisplayName("Duas renovações ao mesmo tempo com o mesmo token contam como reuso")
    void shouldTreatConcurrentRotationAsReuse() {
        RefreshToken current = storedToken("refresh-1");
        when(refreshTokenRepository.markUsed(eq(current.getId()), any(Instant.class))).thenReturn(0);

        assertThrows(SessionExpiredException.class, () -> refreshTokenService.rotate("refresh-1"));
        verify(refreshTokenRepository).revokeAllByUser(eq(1), any(Instant.class));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Token de sessão encerrada deve dar sessão expirada, sem encerrar as outras")
    void shouldRejectRevokedToken() {
        RefreshToken current = storedToken("refresh-1");
        current.setRevokedAt(Instant.now().minus(Duration.ofMinutes(5)));

        assertThrows(SessionExpiredException.class, () -> refreshTokenService.rotate("refresh-1"));
        verify(refreshTokenRepository, never()).revokeAllByUser(any(), any());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Token vencido deve dar sessão expirada")
    void shouldRejectExpiredToken() {
        RefreshToken current = storedToken("refresh-1");
        current.setExpiresAt(Instant.now().minus(Duration.ofSeconds(1)));

        assertThrows(SessionExpiredException.class, () -> refreshTokenService.rotate("refresh-1"));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Conta inativa não renova a sessão")
    void shouldRejectInactiveUser() {
        storedToken("refresh-1");
        user.setStatus(UserStatus.INACTIVE);

        assertThrows(SessionExpiredException.class, () -> refreshTokenService.rotate("refresh-1"));
        verify(refreshTokenRepository, never()).markUsed(any(), any());
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("Logout deve encerrar a sessão do token")
    void shouldRevokeSessionOnLogout() {
        storedToken("refresh-1");

        refreshTokenService.revokeSession("refresh-1");

        verify(refreshTokenRepository).revokeSession(eq(SESSION_ID), any(Instant.class));
    }

    @Test
    @DisplayName("Logout com token desconhecido não faz nada")
    void shouldIgnoreLogoutWithUnknownToken() {
        when(refreshTokenRepository.findByTokenHashWithUser(any())).thenReturn(Optional.empty());

        refreshTokenService.revokeSession("inventado");

        verify(refreshTokenRepository, never()).revokeSession(any(), any());
    }

    @Test
    @DisplayName("Ao emitir um token, deve apagar antes os tokens do usuário vencidos, usados ou revogados há mais de 7 dias")
    void shouldDeleteUserObsoleteTokensBeforeIssuing() {
        Instant before = Instant.now().minus(Duration.ofDays(7));

        refreshTokenService.issue(user, SESSION_ID);

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        InOrder inOrder = inOrder(refreshTokenRepository);
        inOrder.verify(refreshTokenRepository).deleteObsoleteByUser(eq(1), cutoff.capture());
        inOrder.verify(refreshTokenRepository).save(any(RefreshToken.class));
        assertFalse(cutoff.getValue().isBefore(before));
        assertTrue(cutoff.getValue().isBefore(Instant.now().minus(Duration.ofDays(6))));
    }

    @Test
    @DisplayName("A renovação também deve limpar os tokens antigos do usuário")
    void shouldDeleteUserObsoleteTokensOnRotate() {
        RefreshToken current = storedToken("refresh-1");
        when(refreshTokenRepository.markUsed(eq(current.getId()), any(Instant.class))).thenReturn(1);

        refreshTokenService.rotate("refresh-1");

        verify(refreshTokenRepository).deleteObsoleteByUser(eq(1), any(Instant.class));
    }

    @Test
    @DisplayName("Renovação recusada não deve limpar tokens")
    void shouldNotDeleteTokensWhenRotationFails() {
        RefreshToken current = storedToken("refresh-1");
        current.setUsedAt(Instant.now().minus(Duration.ofMinutes(5)));

        assertThrows(SessionExpiredException.class, () -> refreshTokenService.rotate("refresh-1"));
        verify(refreshTokenRepository, never()).deleteObsoleteByUser(any(), any());
    }
}
