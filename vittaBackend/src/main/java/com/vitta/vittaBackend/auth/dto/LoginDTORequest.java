package com.vitta.vittaBackend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginDTORequest(
        @Schema(example = "maria@email.com")
        @NotBlank(message = "O e-mail é obrigatório.")
        String email,

        @Schema(example = "senha1234")
        @NotBlank(message = "A senha é obrigatória.")
        String password
) {
}
