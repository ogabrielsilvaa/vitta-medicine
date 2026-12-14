package com.vitta.vittaBackend.auth;

import com.vitta.vittaBackend.auth.dto.AuthDTOResponse;
import com.vitta.vittaBackend.auth.dto.LoginDTORequest;
import com.vitta.vittaBackend.auth.dto.RefreshTokenDTORequest;
import com.vitta.vittaBackend.config.ApiErrorResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticação", description = "Login, renovação e encerramento da sessão.")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Entrar", description = "Recebe e-mail e senha e abre uma sessão: devolve o access token (header `Authorization: Bearer <token>`), o refresh token e os dados do usuário.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login feito.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = AuthDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.INVALID_CREDENTIALS)
    })
    public ResponseEntity<AuthDTOResponse> login(@RequestBody @Valid LoginDTORequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Renovar a sessão", description = "Troca o refresh token por um novo par de tokens. O refresh token enviado deixa de valer; reenviá-lo encerra todas as sessões da conta. Faça uma renovação por vez.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessão renovada.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = AuthDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.SESSION_EXPIRED)
    })
    public ResponseEntity<AuthDTOResponse> refresh(@RequestBody @Valid RefreshTokenDTORequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @SecurityRequirements
    @Operation(summary = "Sair", description = "Encerra a sessão do refresh token; o access token dela também deixa de valer. Responde 204 mesmo se a sessão já estiver encerrada.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Sessão encerrada."),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION)
    })
    public ResponseEntity<Void> logout(@RequestBody @Valid RefreshTokenDTORequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }
}
