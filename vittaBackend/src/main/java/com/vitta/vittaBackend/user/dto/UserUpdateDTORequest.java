package com.vitta.vittaBackend.user.dto;

import com.vitta.vittaBackend.shared.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Atualização parcial do perfil: campo {@code null} mantém o valor atual. */
public record UserUpdateDTORequest(
        @Schema(example = "Maria Aparecida da Silva")
        @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = "O nome não pode ficar em branco.")
        @Size(max = UserValidation.NAME_MAX, message = UserValidation.NAME_SIZE)
        String name,

        @Schema(example = "(11) 91234-5678")
        @Pattern(regexp = UserValidation.PHONE_PATTERN, message = UserValidation.PHONE_MESSAGE)
        String phone
) {
}
