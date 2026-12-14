package com.vitta.vittaBackend.treatment.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.vitta.vittaBackend.medication.dto.MedicationSummaryDTOResponse;
import com.vitta.vittaBackend.treatment.Treatment;
import com.vitta.vittaBackend.treatment.enums.AlertType;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record TreatmentDTOResponse(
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

        @Schema(example = "INTERVAL")
        FrequencyType frequencyType,

        @Schema(example = "8", description = "`null` em `FIXED_TIMES`.", nullable = true)
        Integer intervalHours,

        @Schema(type = "string", example = "07:00", description = "`null` em `FIXED_TIMES`.", nullable = true)
        @JsonFormat(pattern = "HH:mm")
        LocalTime firstDoseTime,

        @ArraySchema(schema = @Schema(type = "string", example = "08:00"),
                arraySchema = @Schema(description = "`null` em `INTERVAL`.", nullable = true))
        @JsonFormat(pattern = "HH:mm")
        List<LocalTime> times,

        @Schema(example = "PUSH_NOTIFICATION")
        AlertType alertType,

        @Schema(example = "ACTIVE", description = "`ACTIVE` ou `COMPLETED` (encerrado). Excluídos não aparecem.")
        TreatmentStatus status,

        MedicationSummaryDTOResponse medication
) {

    public static TreatmentDTOResponse of(Treatment treatment, MedicationSummaryDTOResponse medication) {
        return new TreatmentDTOResponse(
                treatment.getId(),
                treatment.getName(),
                treatment.getDosage(),
                treatment.getInstructions(),
                treatment.getStartDate(),
                treatment.getEndDate(),
                treatment.getFrequencyType(),
                treatment.getIntervalHours(),
                treatment.getFirstDoseTime(),
                treatment.getTimes(),
                treatment.getAlertType(),
                treatment.getStatus(),
                medication);
    }
}
