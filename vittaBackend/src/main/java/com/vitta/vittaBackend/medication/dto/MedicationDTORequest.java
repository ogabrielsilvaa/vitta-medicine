package com.vitta.vittaBackend.medication.dto;

import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cadastro. O princípio ativo é opcional; em branco é gravado como vazio ({@code null}). */
public record MedicationDTORequest(
        @Schema(example = "Losartana")
        @NotBlank(message = MedicationValidation.NAME_REQUIRED)
        @Size(max = MedicationValidation.TEXT_MAX, message = MedicationValidation.NAME_SIZE)
        String name,

        @Schema(example = "Losartana potássica")
        @Size(max = MedicationValidation.TEXT_MAX, message = MedicationValidation.ACTIVE_INGREDIENT_SIZE)
        String activeIngredient,

        @Schema(example = "TABLETS")
        @NotNull(message = MedicationValidation.UNIT_REQUIRED)
        UnitOfMeasure unitOfMeasure
) {
}
