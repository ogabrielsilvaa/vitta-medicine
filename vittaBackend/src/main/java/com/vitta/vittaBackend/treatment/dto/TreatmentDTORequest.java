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

/** Cadastro. Nome em branco usa o nome do medicamento; alerta não enviado vira {@code PUSH_NOTIFICATION}. */
@ValidSchedule
public record TreatmentDTORequest(
        @Schema(example = "1")
        @NotNull(message = TreatmentValidation.MEDICATION_REQUIRED)
        Integer medicationId,

        @Schema(example = "Pressão", description = "Opcional; em branco usa o nome do medicamento.")
        @Size(max = TreatmentValidation.NAME_MAX, message = TreatmentValidation.NAME_SIZE)
        String name,

        @Schema(example = "1", description = "Quantidade por dose, na unidade do medicamento.")
        @NotNull(message = TreatmentValidation.DOSAGE_REQUIRED)
        @Positive(message = TreatmentValidation.DOSAGE_POSITIVE)
        @Digits(integer = TreatmentValidation.DOSAGE_INTEGER_DIGITS, fraction = TreatmentValidation.DOSAGE_FRACTION_DIGITS,
                message = TreatmentValidation.DOSAGE_DIGITS)
        BigDecimal dosage,

        @Schema(example = "Tomar com água, depois do café da manhã.")
        @Size(max = TreatmentValidation.INSTRUCTIONS_MAX, message = TreatmentValidation.INSTRUCTIONS_SIZE)
        String instructions,

        @Schema(example = "2026-12-15", description = "Pode ser no passado; só são criadas doses de agora em diante.")
        @NotNull(message = TreatmentValidation.START_DATE_REQUIRED)
        LocalDate startDate,

        @Schema(example = "2027-01-14", description = "No máximo 1 ano depois do início.")
        @NotNull(message = TreatmentValidation.END_DATE_REQUIRED)
        LocalDate endDate,

        @Schema(example = "INTERVAL")
        @NotNull(message = TreatmentValidation.FREQUENCY_REQUIRED)
        FrequencyType frequencyType,

        @Schema(example = "8", description = "Obrigatório em `INTERVAL`, de 1 a 168. Não enviar em `FIXED_TIMES`.")
        @Min(value = TreatmentValidation.INTERVAL_MIN, message = TreatmentValidation.INTERVAL_RANGE)
        @Max(value = TreatmentValidation.INTERVAL_MAX, message = TreatmentValidation.INTERVAL_RANGE)
        Integer intervalHours,

        @Schema(type = "string", pattern = "^\\d{2}:\\d{2}$", example = "07:00",
                description = "Só em `INTERVAL`: horário da primeira dose no dia de início. Padrão 08:00.")
        @JsonFormat(pattern = TreatmentValidation.TIME_PATTERN)
        LocalTime firstDoseTime,

        @ArraySchema(schema = @Schema(type = "string", pattern = "^\\d{2}:\\d{2}$", example = "08:00"),
                arraySchema = @Schema(example = "[\"08:00\", \"20:00\"]",
                        description = "Obrigatório em `FIXED_TIMES` (até 24). Repetidos são ignorados. Não enviar em `INTERVAL`."))
        @JsonFormat(pattern = TreatmentValidation.TIME_PATTERN)
        @Size(max = TreatmentValidation.TIMES_MAX, message = TreatmentValidation.TIMES_SIZE)
        List<@NotNull(message = TreatmentValidation.TIME_EMPTY) LocalTime> times,

        @Schema(example = "PUSH_NOTIFICATION", description = "Opcional; padrão `PUSH_NOTIFICATION`.")
        AlertType alertType
) implements ScheduleFields {
}
