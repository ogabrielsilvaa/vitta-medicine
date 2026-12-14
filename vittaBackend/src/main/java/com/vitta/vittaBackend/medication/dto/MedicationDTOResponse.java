package com.vitta.vittaBackend.medication.dto;

import com.vitta.vittaBackend.medication.Medication;
import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import io.swagger.v3.oas.annotations.media.Schema;

public record MedicationDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "Losartana")
        String name,

        @Schema(example = "Losartana potássica", nullable = true)
        String activeIngredient,

        @Schema(example = "EMS", nullable = true)
        String manufacturer,

        @Schema(example = "TABLETS")
        UnitOfMeasure unitOfMeasure,

        @Schema(example = "https://res.cloudinary.com/<cloud>/image/authenticated/s--assinatura--/c_limit,f_auto,h_800,q_auto,w_800/v1/vitta/dev/medications/<id>",
                description = "URL assinada da foto, gerada a cada resposta (não guardar). `null` sem foto.",
                nullable = true)
        String photoUrl
) {

    public static MedicationDTOResponse of(Medication medication, String photoUrl) {
        return new MedicationDTOResponse(
                medication.getId(),
                medication.getName(),
                medication.getActiveIngredient(),
                medication.getManufacturer(),
                medication.getUnitOfMeasure(),
                photoUrl);
    }
}
