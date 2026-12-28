package com.vitta.vittaBackend.medicationcatalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record MedicationSuggestionDTOResponse(
        @Schema(example = "Losartana Potássica")
        String name,

        @Schema(example = "losartana potássica", nullable = true)
        String activeIngredient
) {
}
