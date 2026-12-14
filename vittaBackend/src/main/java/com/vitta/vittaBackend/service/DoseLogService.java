package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.dto.response.doselog.DoseLogDTOResponse;
import com.vitta.vittaBackend.dto.response.treatment.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.entity.DoseLog;
import com.vitta.vittaBackend.entity.Treatment;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.repository.DoseLogRepository;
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
    private final MedicationService medicationService;

    public DoseLogService(DoseLogRepository doseLogRepository, MedicationService medicationService) {
        this.doseLogRepository = doseLogRepository;
        this.medicationService = medicationService;
    }

    /**
     * Registros tomados de {@code from} a {@code to}, os dois dias inclusos, pela hora da tomada.
     *
     * @throws com.vitta.vittaBackend.exception.BusinessRuleException se o período estiver invertido ou passar de 62 dias
     */
    public List<DoseLogDTOResponse> list(Integer userId, LocalDate from, LocalDate to) {
        PeriodValidation.check(from, to);
        return doseLogRepository.findAllOfUserBetween(
                        userId, TreatmentService.VISIBLE, from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public DoseLogDTOResponse get(Integer doseLogId, Integer userId) {
        return doseLogRepository.findVisible(doseLogId, userId, TreatmentService.VISIBLE)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }

    private DoseLogDTOResponse toResponse(DoseLog log) {
        Treatment treatment = log.getDose().getTreatment();
        return DoseLogDTOResponse.of(log,
                TreatmentSummaryDTOResponse.of(treatment, medicationService.toSummary(treatment.getMedication())));
    }
}
