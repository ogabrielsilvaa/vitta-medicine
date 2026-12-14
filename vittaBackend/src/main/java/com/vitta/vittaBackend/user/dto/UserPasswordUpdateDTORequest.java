package com.vitta.vittaBackend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserPasswordUpdateDTORequest(
        @Schema(example = "senha1234")
        @NotBlank(message = "Informe a senha atual.")
        String currentPassword,

        @Schema(example = "novaSenha5678")
        @NotBlank(message = "Informe a nova senha.")
        @Size(min = 8, max = 72, message = UserValidation.PASSWORD_MESSAGE)
        String newPassword
) {
}
