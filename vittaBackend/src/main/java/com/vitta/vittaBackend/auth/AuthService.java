package com.vitta.vittaBackend.auth;

import com.vitta.vittaBackend.auth.RefreshTokenService.Rotation;
import com.vitta.vittaBackend.auth.dto.AuthDTOResponse;
import com.vitta.vittaBackend.auth.dto.LoginDTORequest;
import com.vitta.vittaBackend.dose.DoseRetentionService;
import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import com.vitta.vittaBackend.security.JwtTokenService;
import com.vitta.vittaBackend.security.support.UserDetailsImpl;
import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.UserRepository;
import com.vitta.vittaBackend.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import java.util.UUID;

import static com.vitta.vittaBackend.shared.TextNormalizer.normalizeEmail;

/**
 * Login, renovação e logout. Cada login abre uma sessão nova (access token + refresh token). O login e a renovação
 * também aplicam a retenção de 12 meses aos dados do usuário.
 * Credenciais inválidas ou conta {@code INACTIVE} no login geram {@code AuthenticationException} (401).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;
    private final UserService userService;
    private final UserRepository userRepository;
    private final DoseRetentionService doseRetentionService;
    private final ErrorLogService errorLogService;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtTokenService jwtTokenService,
            RefreshTokenService refreshTokenService,
            UserService userService,
            UserRepository userRepository,
            DoseRetentionService doseRetentionService,
            ErrorLogService errorLogService) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
        this.userService = userService;
        this.userRepository = userRepository;
        this.doseRetentionService = doseRetentionService;
        this.errorLogService = errorLogService;
    }

    public AuthDTOResponse login(LoginDTORequest request) {
        String email = normalizeEmail(request.email());

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (AuthenticationException e) {
            logRefusedLogin(email, e);
            throw e;
        }
        User user = ((UserDetailsImpl) authentication.getPrincipal()).getUser();

        UUID sessionId = UUID.randomUUID();
        String refreshToken = refreshTokenService.issue(user, sessionId);
        log.info("[AUTENTICACAO] - Login realizado | userId={} sessionId={}", user.getId(), sessionId);
        purgeExpiredData(user);
        return response(user, sessionId, refreshToken);
    }

    /** @throws com.vitta.vittaBackend.exception.SessionExpiredException se o refresh token não valer mais */
    public AuthDTOResponse refresh(String refreshToken) {
        Rotation rotation = refreshTokenService.rotate(refreshToken);
        log.debug("[AUTENTICACAO] - Sessão renovada | userId={} sessionId={}", rotation.user().getId(), rotation.sessionId());
        purgeExpiredData(rotation.user());
        return response(rotation.user(), rotation.sessionId(), rotation.refreshToken());
    }

    /** Encerra a sessão do refresh token; token desconhecido ou já encerrado não gera erro. */
    public void logout(String refreshToken) {
        refreshTokenService.revokeSession(refreshToken);
    }

    /**
     * Retenção de 12 meses dos dados do usuário. Uma falha não derruba o login nem a renovação (o token novo já foi
     * gravado e se perderia); a limpeza é refeita no próximo login.
     */
    private void purgeExpiredData(User user) {
        try {
            doseRetentionService.purgeExpired(user.getId());
        } catch (RuntimeException e) {
            log.warn("[RETENCAO] - Falha na limpeza dos dados antigos | userId={}", user.getId(), e);
            errorLogService.record(ErrorSource.RETENTION, e);
        }
    }

    /** O e-mail nunca vai para o log: a tentativa é identificada pelo id da conta, nulo se o e-mail não existir. */
    private void logRefusedLogin(String email, AuthenticationException e) {
        Integer userId = userRepository.findByEmail(email).map(User::getId).orElse(null);
        String reason;
        if (e instanceof DisabledException) {
            reason = "INACTIVE_ACCOUNT";
        } else if (userId == null) {
            reason = "UNKNOWN_EMAIL";
        } else if (e instanceof BadCredentialsException) {
            reason = "WRONG_PASSWORD";
        } else {
            reason = e.getClass().getSimpleName();
        }
        log.warn("[AUTENTICACAO] - Login recusado | userId={} reason={}", userId, reason);
    }

    private AuthDTOResponse response(User user, UUID sessionId, String refreshToken) {
        String accessToken = jwtTokenService.generateToken(user, sessionId);
        return new AuthDTOResponse(accessToken, refreshToken, userService.toResponse(user));
    }
}
