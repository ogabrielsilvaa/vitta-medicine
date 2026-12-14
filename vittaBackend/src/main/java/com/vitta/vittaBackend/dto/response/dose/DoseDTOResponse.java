package com.vitta.vittaBackend.dto.response.dose;

import com.vitta.vittaBackend.dto.response.medicamentoHistorico.MedicamentoHistoricoResumoDTOResponse;
import com.vitta.vittaBackend.dto.response.treatment.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.entity.Dose;
import com.vitta.vittaBackend.enums.dose.DoseStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public record DoseDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "2026-12-15T08:00:00")
        LocalDateTime scheduledAt,

        @Schema(example = "PENDING", description = "`PENDING`, `TAKEN` ou `MISSED` (pendente há mais de 2 horas; ainda pode ser tomada).")
        DoseStatus status,

        TreatmentSummaryDTOResponse treatment,

        @Schema(description = "Registro da tomada; `null` enquanto a dose não foi tomada.", nullable = true)
        MedicamentoHistoricoResumoDTOResponse log
) {

    public static DoseDTOResponse of(Dose dose, DoseStatus status, TreatmentSummaryDTOResponse treatment) {
        return new DoseDTOResponse(
                dose.getId(),
                dose.getScheduledAt(),
                status,
                treatment,
                dose.getDoseLog() != null ? new MedicamentoHistoricoResumoDTOResponse(dose.getDoseLog()) : null);
    }
}
