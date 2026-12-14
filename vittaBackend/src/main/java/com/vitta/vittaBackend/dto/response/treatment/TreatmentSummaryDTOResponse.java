package com.vitta.vittaBackend.dto.response.treatment;

import com.vitta.vittaBackend.dto.response.medication.MedicationSummaryDTOResponse;
import com.vitta.vittaBackend.entity.Treatment;
import com.vitta.vittaBackend.enums.AlertType;
import com.vitta.vittaBackend.enums.treatment.TreatmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Resumo do tratamento usado dentro das respostas de dose e histórico. */
public record TreatmentSummaryDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "Pressão")
        String name,

        @Schema(example = "1", description = "Quantidade por dose, na unidade do medicamento (`medication.unitOfMeasure`).")
        BigDecimal dosage,

        @Schema(example = "Tomar com água, depois do café da manhã.", nullable = true)
        String instructions,

        @Schema(example = "2026-12-15")
        LocalDate startDate,

        @Schema(example = "2027-01-14")
        LocalDate endDate,

        @Schema(example = "PUSH_NOTIFICATION", description = "Como o app avisa a hora de cada dose.")
        AlertType alertType,

        @Schema(example = "ACTIVE", description = "`ACTIVE`, `COMPLETED` ou `INACTIVE` (excluído).")
        TreatmentStatus status,

        MedicationSummaryDTOResponse medication
) {

    public static TreatmentSummaryDTOResponse of(Treatment treatment, MedicationSummaryDTOResponse medication) {
        return new TreatmentSummaryDTOResponse(
                treatment.getId(),
                treatment.getName(),
                treatment.getDosage(),
                treatment.getInstructions(),
                treatment.getStartDate(),
                treatment.getEndDate(),
                treatment.getAlertType(),
                treatment.getStatus(),
                medication);
    }
}
