package com.vitta.vittaBackend.dto.response.dose;

import com.vitta.vittaBackend.entity.Dose;
import com.vitta.vittaBackend.enums.dose.DoseStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** Resumo da dose usado dentro da resposta do histórico. */
public record DoseSummaryDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "2026-12-15T08:00:00")
        LocalDateTime scheduledAt,

        @Schema(example = "TAKEN")
        DoseStatus status
) {

    public static DoseSummaryDTOResponse of(Dose dose) {
        return new DoseSummaryDTOResponse(dose.getId(), dose.getScheduledAt(), dose.getStatus());
    }
}
