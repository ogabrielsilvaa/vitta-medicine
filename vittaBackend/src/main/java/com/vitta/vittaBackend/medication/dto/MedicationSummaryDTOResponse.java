package com.vitta.vittaBackend.medication.dto;

import com.vitta.vittaBackend.medication.Medication;
import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import io.swagger.v3.oas.annotations.media.Schema;

/** Resumo do medicamento usado dentro das respostas de tratamento, dose e histórico. */
public record MedicationSummaryDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "Losartana")
        String name,

        @Schema(example = "TABLETS", description = "Unidade em que a dose do tratamento é contada.")
        UnitOfMeasure unitOfMeasure,

        @Schema(description = "URL assinada da foto, gerada a cada resposta (não guardar). `null` sem foto.", nullable = true)
        String photoUrl
) {

    public static MedicationSummaryDTOResponse of(Medication medication, String photoUrl) {
        return new MedicationSummaryDTOResponse(medication.getId(), medication.getName(), medication.getUnitOfMeasure(), photoUrl);
    }
}
