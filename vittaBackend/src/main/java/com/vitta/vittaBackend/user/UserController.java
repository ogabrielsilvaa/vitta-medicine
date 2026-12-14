package com.vitta.vittaBackend.user;

import com.vitta.vittaBackend.config.ApiErrorResponses;
import com.vitta.vittaBackend.security.support.UserDetailsImpl;
import com.vitta.vittaBackend.user.dto.UserDTORequest;
import com.vitta.vittaBackend.user.dto.UserDTOResponse;
import com.vitta.vittaBackend.user.dto.UserPasswordUpdateDTORequest;
import com.vitta.vittaBackend.user.dto.UserUpdateDTORequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Usuário", description = "Cadastro e dados do usuário logado.")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @SecurityRequirements
    @Operation(summary = "Cadastrar usuário", description = "Cria a conta. Se o e-mail pertencer a uma conta excluída, ela é reativada com os novos dados (nome, telefone e senha), mantendo o histórico e a foto.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Conta criada ou reativada.",
                    headers = @Header(name = "Location", description = "/api/users/me"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = UserDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "409", ref = ApiErrorResponses.EMAIL_IN_USE)
    })
    public ResponseEntity<UserDTOResponse> register(@RequestBody @Valid UserDTORequest request) {
        UserDTOResponse user = userService.register(request);
        return ResponseEntity.created(URI.create("/api/users/me")).body(user);
    }

    @GetMapping("/me")
    @Operation(summary = "Buscar meu perfil")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil do usuário logado.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = UserDTOResponse.class))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED)
    })
    public ResponseEntity<UserDTOResponse> getProfile(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(userService.getProfile(userDetails.getUserId()));
    }

    @PatchMapping("/me")
    @Operation(summary = "Atualizar meu perfil", description = "Atualiza nome e/ou telefone; campos não enviados ficam como estão.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil atualizado.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = UserDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED)
    })
    public ResponseEntity<UserDTOResponse> updateProfile(
            @RequestBody @Valid UserUpdateDTORequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(userService.updateProfile(userDetails.getUserId(), request));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Excluir minha conta", description = "Exclusão lógica: a conta fica inativa e todas as sessões são encerradas. Um novo cadastro com o mesmo e-mail reativa a conta.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Conta excluída."),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED)
    })
    public ResponseEntity<Void> deactivate(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        userService.deactivate(userDetails.getUserId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/me/password")
    @Operation(summary = "Trocar minha senha", description = "Exige a senha atual. A sessão atual continua; as dos outros aparelhos são encerradas.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Senha trocada."),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.WRONG_CURRENT_PASSWORD)
    })
    public ResponseEntity<Void> changePassword(
            @RequestBody @Valid UserPasswordUpdateDTORequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        userService.changePassword(userDetails.getUserId(), userDetails.getSessionId(), request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping(value = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Enviar ou trocar minha foto", description = "Multipart com a parte `photo`: JPG, PNG ou WebP, até 5 MB. A foto anterior é apagada.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Foto salva; `photoUrl` traz a URL assinada da nova foto.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = UserDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.BAD_REQUEST),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "413", ref = ApiErrorResponses.PHOTO_TOO_LARGE),
            @ApiResponse(responseCode = "415", ref = ApiErrorResponses.PHOTO_UNSUPPORTED),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.PHOTO_MISSING)
    })
    public ResponseEntity<UserDTOResponse> updatePhoto(
            @RequestPart("photo") MultipartFile photo,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(userService.updatePhoto(userDetails.getUserId(), photo));
    }

    @DeleteMapping("/me/photo")
    @Operation(summary = "Remover minha foto", description = "Apaga a foto. Sem foto, não faz nada e responde 204 do mesmo jeito.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Foto removida (ou já não havia foto)."),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED)
    })
    public ResponseEntity<Void> removePhoto(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        userService.removePhoto(userDetails.getUserId());
        return ResponseEntity.noContent().build();
    }
}
