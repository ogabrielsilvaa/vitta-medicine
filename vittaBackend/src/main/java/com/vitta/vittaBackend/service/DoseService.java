package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.dto.request.dose.DoseTakeDTORequest;
import com.vitta.vittaBackend.dto.response.dose.DoseDTOResponse;
import com.vitta.vittaBackend.dto.response.treatment.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.entity.Dose;
import com.vitta.vittaBackend.entity.MedicamentoHistorico;
import com.vitta.vittaBackend.enums.dose.DoseStatus;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.repository.DoseRepository;
import com.vitta.vittaBackend.repository.TreatmentRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Consulta e tomada das doses. Só aparecem doses de tratamentos ativos ou encerrados do próprio usuário;
 * as de tratamento excluído dão 404.
 */
@Service
public class DoseService {

    static final int MAX_PERIOD_DAYS = 62;
    static final Duration MISSED_AFTER = Duration.ofHours(2);
    static final Duration EARLIEST_TAKE = Duration.ofHours(2);
    static final String NOT_FOUND = "Dose não encontrada.";
    static final String PERIOD_INVERTED = "A data final não pode ser antes da data inicial.";
    static final String PERIOD_TOO_LONG = "Escolha um período de até 62 dias.";
    static final String ALREADY_TAKEN = "Esta dose já foi marcada como tomada.";
    static final String TOO_EARLY = "Ainda é cedo para esta dose. Ela pode ser marcada como tomada a partir de 2 horas antes do horário.";

    private final DoseRepository doseRepository;
    private final TreatmentRepository treatmentRepository;
    private final TreatmentService treatmentService;
    private final MedicationService medicationService;
    private final Clock clock;

    public DoseService(
            DoseRepository doseRepository,
            TreatmentRepository treatmentRepository,
            TreatmentService treatmentService,
            MedicationService medicationService,
            Clock clock) {
        this.doseRepository = doseRepository;
        this.treatmentRepository = treatmentRepository;
        this.treatmentService = treatmentService;
        this.medicationService = medicationService;
        this.clock = clock;
    }

    /**
     * Doses do usuário de {@code from} a {@code to}, os dois dias inclusos.
     *
     * @throws BusinessRuleException se o período estiver invertido ou passar de 62 dias
     */
    public List<DoseDTOResponse> list(Integer userId, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BusinessRuleException(PERIOD_INVERTED);
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_PERIOD_DAYS) {
            throw new BusinessRuleException(PERIOD_TOO_LONG);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return doseRepository.findAllOfUserBetween(userId, TreatmentService.VISIBLE, from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                .stream()
                .map(dose -> toResponse(dose, now))
                .toList();
    }

    public DoseDTOResponse get(Integer doseId, Integer userId) {
        return toResponse(findVisible(doseId, userId), LocalDateTime.now(clock));
    }

    /** @throws ResourceNotFoundException se o tratamento não existir, estiver excluído ou for de outro usuário */
    public List<DoseDTOResponse> listByTreatment(Integer treatmentId, Integer userId) {
        treatmentRepository.findByIdAndUserIdAndStatusIn(treatmentId, userId, TreatmentService.VISIBLE)
                .orElseThrow(() -> new ResourceNotFoundException(TreatmentService.NOT_FOUND));
        LocalDateTime now = LocalDateTime.now(clock);
        return doseRepository.findAllByTreatmentIdOrdered(treatmentId)
                .stream()
                .map(dose -> toResponse(dose, now))
                .toList();
    }

    /**
     * Marca a dose como tomada agora e cria o registro no histórico; sem {@code takenDose}, vale a dose do tratamento.
     * Se era a última pendente do tratamento ativo, ele é encerrado.
     *
     * @throws BusinessRuleException se a dose já foi tomada ou se faltam mais de 2 horas para o horário
     */
    @Transactional
    public DoseDTOResponse take(Integer doseId, Integer userId, DoseTakeDTORequest request) {
        Dose dose = findVisible(doseId, userId);
        LocalDateTime now = LocalDateTime.now(clock);

        if (dose.getStatus() != DoseStatus.PENDING) {
            throw new BusinessRuleException(ALREADY_TAKEN);
        }
        if (now.isBefore(dose.getScheduledAt().minus(EARLIEST_TAKE))) {
            throw new BusinessRuleException(TOO_EARLY);
        }

        BigDecimal takenDose = request != null && request.takenDose() != null ? request.takenDose() : dose.getTreatment().getDosage();
        String notes = request != null ? trimToNull(request.notes()) : null;

        MedicamentoHistorico log = new MedicamentoHistorico();
        log.setDose(dose);
        log.setUser(dose.getUser());
        log.setHoraDoUso(now);
        log.setDoseTomada(takenDose);
        log.setObservacao(notes);

        dose.setDoseLog(log);
        dose.setStatus(DoseStatus.TAKEN);
        Dose saved = doseRepository.save(dose);

        treatmentService.completeIfNoUpcomingDoses(saved.getTreatment());
        return toResponse(saved, now);
    }

    /** {@code MISSED} quando a dose está pendente e o horário passou há mais de 2 horas. */
    static DoseStatus displayStatus(Dose dose, LocalDateTime now) {
        if (dose.getStatus() == DoseStatus.PENDING && dose.getScheduledAt().plus(MISSED_AFTER).isBefore(now)) {
            return DoseStatus.MISSED;
        }
        return dose.getStatus();
    }

    private DoseDTOResponse toResponse(Dose dose, LocalDateTime now) {
        TreatmentSummaryDTOResponse treatment = TreatmentSummaryDTOResponse.of(
                dose.getTreatment(), medicationService.toSummary(dose.getTreatment().getMedication()));
        return DoseDTOResponse.of(dose, displayStatus(dose, now), treatment);
    }

    private Dose findVisible(Integer doseId, Integer userId) {
        return doseRepository.findByIdAndUserIdAndTreatmentStatusIn(doseId, userId, TreatmentService.VISIBLE)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
