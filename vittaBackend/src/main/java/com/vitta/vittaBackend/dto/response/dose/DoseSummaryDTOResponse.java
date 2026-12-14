package com.vitta.vittaBackend.dto.response.dose;

import com.vitta.vittaBackend.entity.Dose;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** Resumo da dose usado dentro da resposta do histórico. */
public record DoseSummaryDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "2026-12-15T08:00:00", description = "Horário previsto da dose.")
        LocalDateTime scheduledAt
) {

    public static DoseSummaryDTOResponse of(Dose dose) {
        return new DoseSummaryDTOResponse(dose.getId(), dose.getScheduledAt());
    }
}
