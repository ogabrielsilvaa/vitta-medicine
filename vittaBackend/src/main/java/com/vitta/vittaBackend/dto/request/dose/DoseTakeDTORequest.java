package com.vitta.vittaBackend.dto.request.dose;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Corpo opcional do take; a hora da tomada é a do servidor. */
public record DoseTakeDTORequest(
        @Schema(example = "1", description = "Quantidade tomada, na unidade do medicamento. Se não vier, vale a dose do tratamento.",
                nullable = true)
        @Positive(message = "A dose deve ser maior que zero.")
        @Digits(integer = 5, fraction = 2, message = "Informe a dose com no máximo 2 casas depois da vírgula.")
        BigDecimal takenDose,

        @Schema(example = "Tomei depois do almoço.", nullable = true)
        @Size(max = 255, message = "A observação pode ter no máximo 255 letras.")
        String notes
) {
}
