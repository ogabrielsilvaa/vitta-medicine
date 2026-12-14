package com.vitta.vittaBackend.dto.response.doselog;

import com.vitta.vittaBackend.entity.DoseLog;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Resumo do registro da tomada, usado dentro da resposta da dose. */
public record DoseLogSummaryDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "2026-12-15T08:05:00", description = "Hora em que a dose foi marcada como tomada (hora do servidor).")
        LocalDateTime takenAt,

        @Schema(example = "1", description = "Quantidade tomada, na unidade do medicamento.")
        BigDecimal takenDose,

        @Schema(example = "Tomei depois do almoço.", nullable = true)
        String notes
) {

    public static DoseLogSummaryDTOResponse of(DoseLog log) {
        return new DoseLogSummaryDTOResponse(log.getId(), log.getTakenAt(), log.getTakenDose(), log.getNotes());
    }
}
