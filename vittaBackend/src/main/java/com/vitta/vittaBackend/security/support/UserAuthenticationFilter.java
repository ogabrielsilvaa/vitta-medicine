package com.vitta.vittaBackend.security.support;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.vitta.vittaBackend.auth.RefreshTokenService;
import com.vitta.vittaBackend.security.JwtTokenService;
import com.vitta.vittaBackend.security.JwtTokenService.AccessTokenClaims;
import com.vitta.vittaBackend.user.UserRepository;
import com.vitta.vittaBackend.web.RequestIdFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Autentica cada requisição pelo JWT do header {@code Authorization: Bearer}. Com token inválido, sessão
 * encerrada (logout, troca de senha, exclusão da conta) ou conta inexistente/{@code INACTIVE}, a requisição
 * segue sem autenticação e o Spring Security responde 401 nas rotas protegidas.
 */
@Component
public class UserAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(UserAuthenticationFilter.class);

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;
    private final UserRepository userRepository;

    public UserAuthenticationFilter(
            JwtTokenService jwtTokenService,
            RefreshTokenService refreshTokenService,
            UserRepository userRepository) {
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authorizationHeader = request.getHeader("Authorization");
        if (authorizationHeader != null && authorizationHeader.startsWith(BEARER_PREFIX)) {
            authenticate(authorizationHeader.substring(BEARER_PREFIX.length()), request);
        }

        filterChain.doFilter(request, response);
    }

    private void authenticate(String token, HttpServletRequest request) {
        AccessTokenClaims claims;
        try {
            claims = jwtTokenService.verify(token);
        } catch (JWTVerificationException e) {
            log.debug("[SEGURANCA] - Token recusado | reason={}", e.getClass().getSimpleName());
            return;
        }

        if (!refreshTokenService.isSessionActive(claims.sessionId())) {
            log.debug("[SEGURANCA] - Token recusado | reason=SESSION_ENDED userId={} sessionId={}", claims.userId(), claims.sessionId());
            return;
        }

        userRepository.findById(claims.userId())
                .map(user -> new UserDetailsImpl(user, claims.sessionId()))
                .filter(UserDetailsImpl::isEnabled)
                .ifPresentOrElse(userDetails -> {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    MDC.put(RequestIdFilter.MDC_USER_ID, String.valueOf(claims.userId()));
                }, () -> log.debug("[SEGURANCA] - Token recusado | reason=INACTIVE_ACCOUNT userId={}", claims.userId()));
    }
}
