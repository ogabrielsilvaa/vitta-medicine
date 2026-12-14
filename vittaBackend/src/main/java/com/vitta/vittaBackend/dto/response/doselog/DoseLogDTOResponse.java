package com.vitta.vittaBackend.dto.response.doselog;

import com.vitta.vittaBackend.dto.response.dose.DoseSummaryDTOResponse;
import com.vitta.vittaBackend.dto.response.treatment.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.entity.DoseLog;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DoseLogDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "2026-12-15T08:05:00", description = "Hora em que a dose foi marcada como tomada (hora do servidor).")
        LocalDateTime takenAt,

        @Schema(example = "1", description = "Quantidade tomada, na unidade do medicamento (`treatment.medication.unitOfMeasure`).")
        BigDecimal takenDose,

        @Schema(example = "Tomei depois do almoço.", nullable = true)
        String notes,

        DoseSummaryDTOResponse dose,

        TreatmentSummaryDTOResponse treatment
) {

    public static DoseLogDTOResponse of(DoseLog log, TreatmentSummaryDTOResponse treatment) {
        return new DoseLogDTOResponse(
                log.getId(),
                log.getTakenAt(),
                log.getTakenDose(),
                log.getNotes(),
                DoseSummaryDTOResponse.of(log.getDose()),
                treatment);
    }
}
