package com.vitta.vittaBackend.dose.dto;

import com.vitta.vittaBackend.treatment.dto.TreatmentValidation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Corpo opcional do take; a hora da tomada é a do servidor. */
public record DoseTakeDTORequest(
        @Schema(example = "1", description = "Quantidade tomada, na unidade do medicamento. Se não vier, vale a dose do tratamento.",
                nullable = true)
        @Positive(message = TreatmentValidation.DOSAGE_POSITIVE)
        @Digits(integer = TreatmentValidation.DOSAGE_INTEGER_DIGITS, fraction = TreatmentValidation.DOSAGE_FRACTION_DIGITS,
                message = TreatmentValidation.DOSAGE_DIGITS)
        BigDecimal takenDose,

        @Schema(example = "Tomei depois do almoço.", nullable = true)
        @Size(max = 255, message = "A observação pode ter no máximo 255 letras.")
        String notes
) {
}
