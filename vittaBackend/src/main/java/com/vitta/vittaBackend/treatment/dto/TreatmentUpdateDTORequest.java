package com.vitta.vittaBackend.treatment.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.vitta.vittaBackend.treatment.enums.AlertType;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Atualização parcial: campo {@code null} mantém o valor atual. O medicamento não muda.
 * Nome em branco volta a ser o nome do medicamento; instruções em branco são apagadas.
 * Ao trocar a frequência, mandar junto os campos que ela exige.
 */
@ValidSchedule
public record TreatmentUpdateDTORequest(
        @Schema(example = "Pressão", description = "Em branco volta a ser o nome do medicamento.")
        @Size(max = TreatmentValidation.NAME_MAX, message = TreatmentValidation.NAME_SIZE)
        String name,

        @Schema(example = "1")
        @Positive(message = TreatmentValidation.DOSAGE_POSITIVE)
        @Digits(integer = TreatmentValidation.DOSAGE_INTEGER_DIGITS, fraction = TreatmentValidation.DOSAGE_FRACTION_DIGITS,
                message = TreatmentValidation.DOSAGE_DIGITS)
        BigDecimal dosage,

        @Schema(example = "Tomar com água, depois do café da manhã.", description = "Em branco apaga o valor.")
        @Size(max = TreatmentValidation.INSTRUCTIONS_MAX, message = TreatmentValidation.INSTRUCTIONS_SIZE)
        String instructions,

        @Schema(example = "2026-12-15")
        LocalDate startDate,

        @Schema(example = "2027-01-14")
        LocalDate endDate,

        @Schema(example = "INTERVAL")
        FrequencyType frequencyType,

        @Schema(example = "8", description = "De 1 a 168. Só para tratamento (ou nova frequência) `INTERVAL`.")
        @Min(value = TreatmentValidation.INTERVAL_MIN, message = TreatmentValidation.INTERVAL_RANGE)
        @Max(value = TreatmentValidation.INTERVAL_MAX, message = TreatmentValidation.INTERVAL_RANGE)
        Integer intervalHours,

        @Schema(type = "string", pattern = "^\\d{2}:\\d{2}$", example = "07:00",
                description = "Só para tratamento (ou nova frequência) `INTERVAL`.")
        @JsonFormat(pattern = TreatmentValidation.TIME_PATTERN)
        LocalTime firstDoseTime,

        @ArraySchema(schema = @Schema(type = "string", pattern = "^\\d{2}:\\d{2}$", example = "08:00"),
                arraySchema = @Schema(example = "[\"08:00\", \"20:00\"]",
                        description = "Só para tratamento (ou nova frequência) `FIXED_TIMES`; substitui a lista inteira."))
        @JsonFormat(pattern = TreatmentValidation.TIME_PATTERN)
        @Size(max = TreatmentValidation.TIMES_MAX, message = TreatmentValidation.TIMES_SIZE)
        List<@NotNull(message = TreatmentValidation.TIME_EMPTY) LocalTime> times,

        @Schema(example = "ALARM", description = "Muda o alerta das doses futuras, sem gerar as doses de novo.")
        AlertType alertType
) implements ScheduleFields {
}
