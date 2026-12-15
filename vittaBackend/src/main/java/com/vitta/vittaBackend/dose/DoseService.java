package com.vitta.vittaBackend.dose;

import com.vitta.vittaBackend.dose.dto.DoseDTOResponse;
import com.vitta.vittaBackend.dose.dto.DoseTakeDTORequest;
import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.doselog.DoseLog;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.medication.MedicationService;
import com.vitta.vittaBackend.shared.PeriodValidation;
import com.vitta.vittaBackend.treatment.TreatmentService;
import com.vitta.vittaBackend.treatment.dto.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static com.vitta.vittaBackend.shared.TextNormalizer.trimToNull;

/**
 * Consulta e tomada das doses. Só aparecem doses de tratamentos ativos ou encerrados do próprio usuário;
 * as de tratamento excluído dão 404.
 */
@Service
public class DoseService {

    private static final Logger log = LoggerFactory.getLogger(DoseService.class);

    static final Duration EARLIEST_TAKE = Duration.ofHours(2);
    static final String NOT_FOUND = "Dose não encontrada.";
    static final String ALREADY_TAKEN = "Esta dose já foi marcada como tomada.";
    static final String TOO_EARLY = "Ainda é cedo para esta dose. Ela pode ser marcada como tomada a partir de 2 horas antes do horário.";

    private final DoseRepository doseRepository;
    private final TreatmentService treatmentService;
    private final MedicationService medicationService;
    private final Clock clock;

    public DoseService(
            DoseRepository doseRepository,
            TreatmentService treatmentService,
            MedicationService medicationService,
            Clock clock) {
        this.doseRepository = doseRepository;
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
        PeriodValidation.check(from, to);
        LocalDateTime now = LocalDateTime.now(clock);
        return doseRepository.findAllOfUserBetween(userId, TreatmentStatus.VISIBLE, from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                .stream()
                .map(dose -> toResponse(dose, now))
                .toList();
    }

    public DoseDTOResponse get(Integer doseId, Integer userId) {
        return toResponse(findVisible(doseId, userId), LocalDateTime.now(clock));
    }

    /** @throws ResourceNotFoundException se o tratamento não existir, estiver excluído ou for de outro usuário */
    public List<DoseDTOResponse> listByTreatment(Integer treatmentId, Integer userId) {
        treatmentService.findVisible(treatmentId, userId);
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
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);

        if (dose.getStatus() != DoseStatus.PENDING) {
            throw new BusinessRuleException(ALREADY_TAKEN);
        }
        if (now.isBefore(dose.getScheduledAt().minus(EARLIEST_TAKE))) {
            throw new BusinessRuleException(TOO_EARLY);
        }

        BigDecimal takenDose = request != null && request.takenDose() != null ? request.takenDose() : dose.getTreatment().getDosage();
        String notes = request != null ? trimToNull(request.notes()) : null;

        DoseLog doseLog = new DoseLog();
        doseLog.setDose(dose);
        doseLog.setUser(dose.getUser());
        doseLog.setTakenAt(now);
        doseLog.setTakenDose(takenDose);
        doseLog.setNotes(notes);

        dose.setDoseLog(doseLog);
        dose.setStatus(DoseStatus.TAKEN);
        Dose saved = doseRepository.save(dose);
        log.info("[DOSE] - Dose tomada | doseId={} treatmentId={}", saved.getId(), saved.getTreatment().getId());

        treatmentService.completeIfNoUpcomingDoses(saved.getTreatment());
        return toResponse(saved, now);
    }

    private DoseDTOResponse toResponse(Dose dose, LocalDateTime now) {
        TreatmentSummaryDTOResponse treatment = TreatmentSummaryDTOResponse.of(
                dose.getTreatment(), medicationService.toSummary(dose.getTreatment().getMedication()));
        return DoseDTOResponse.of(dose, dose.displayStatus(now), treatment);
    }

    private Dose findVisible(Integer doseId, Integer userId) {
        return doseRepository.findByIdAndUserIdAndTreatmentStatusIn(doseId, userId, TreatmentStatus.VISIBLE)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }
}
