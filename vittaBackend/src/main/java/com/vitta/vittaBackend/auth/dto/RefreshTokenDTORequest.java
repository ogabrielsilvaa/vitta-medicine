package com.vitta.vittaBackend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record RefreshTokenDTORequest(
        @Schema(example = "q3Vb0x8kq7mS2nZr4tYw1eLp9aJc6uHd5fGi0oKsXyE")
        @NotBlank(message = "O refresh token é obrigatório.")
        String refreshToken
) {
}
