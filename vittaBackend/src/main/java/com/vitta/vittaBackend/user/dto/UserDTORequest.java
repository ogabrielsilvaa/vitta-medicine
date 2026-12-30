package com.vitta.vittaBackend.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cadastro. O telefone aceita formatação (é gravado só com os dígitos); o e-mail chega sem espaços nas pontas. */
public record UserDTORequest(
        @Schema(example = "Maria Aparecida da Silva")
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = UserValidation.NAME_MAX, message = UserValidation.NAME_SIZE)
        String name,

        @Schema(example = "(11) 91234-5678")
        @NotBlank(message = "O telefone é obrigatório.")
        @Pattern(regexp = UserValidation.PHONE_PATTERN, message = UserValidation.PHONE_MESSAGE)
        String phone,

        @Schema(example = "maria@email.com")
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "O formato do e-mail é inválido.")
        @Size(max = 255, message = "O e-mail é longo demais.")
        String email,

        @Schema(example = "senha1234")
        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 8, max = 72, message = UserValidation.PASSWORD_MESSAGE)
        String password
) {

    public UserDTORequest {
        email = email != null ? email.trim() : null;
    }
}
