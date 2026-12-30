package com.vitta.vittaBackend.doselog;

import com.vitta.vittaBackend.doselog.dto.DoseLogDTOResponse;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.shared.PeriodValidation;
import com.vitta.vittaBackend.treatment.TreatmentService;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * Consulta do histórico de doses tomadas. Os registros nascem só no take da dose; os de tratamento excluído não aparecem.
 */
@Service
public class DoseLogService {

    static final String NOT_FOUND = "Registro de dose tomada não encontrado.";

    private final DoseLogRepository doseLogRepository;
    private final TreatmentService treatmentService;

    public DoseLogService(DoseLogRepository doseLogRepository, TreatmentService treatmentService) {
        this.doseLogRepository = doseLogRepository;
        this.treatmentService = treatmentService;
    }

    /**
     * Registros tomados de {@code from} a {@code to}, os dois dias inclusos, pela hora da tomada.
     *
     * @throws com.vitta.vittaBackend.exception.BusinessRuleException se o período estiver invertido ou passar de 62 dias
     */
    public List<DoseLogDTOResponse> list(Integer userId, LocalDate from, LocalDate to) {
        PeriodValidation.check(from, to);
        return doseLogRepository.findAllOfUserBetween(
                        userId, TreatmentStatus.VISIBLE, from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public DoseLogDTOResponse get(Integer doseLogId, Integer userId) {
        return doseLogRepository.findVisible(doseLogId, userId, TreatmentStatus.VISIBLE)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }

    private DoseLogDTOResponse toResponse(DoseLog log) {
        return DoseLogDTOResponse.of(log, treatmentService.toSummary(log.getDose().getTreatment()));
    }
}
