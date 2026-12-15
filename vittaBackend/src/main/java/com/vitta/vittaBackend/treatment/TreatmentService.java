package com.vitta.vittaBackend.treatment;

import com.vitta.vittaBackend.dose.Dose;
import com.vitta.vittaBackend.dose.DoseRepository;
import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.medication.Medication;
import com.vitta.vittaBackend.medication.MedicationRepository;
import com.vitta.vittaBackend.medication.MedicationService;
import com.vitta.vittaBackend.medication.enums.MedicationStatus;
import com.vitta.vittaBackend.treatment.dto.TreatmentDTORequest;
import com.vitta.vittaBackend.treatment.dto.TreatmentDTOResponse;
import com.vitta.vittaBackend.treatment.dto.TreatmentUpdateDTORequest;
import com.vitta.vittaBackend.treatment.enums.AlertType;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import com.vitta.vittaBackend.treatment.support.DoseScheduler;
import com.vitta.vittaBackend.user.UserRepository;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.vitta.vittaBackend.shared.TextNormalizer.trimToNull;

/**
 * Regras dos tratamentos e da geração das doses. Só tratamentos {@code ACTIVE} e {@code COMPLETED} do próprio
 * usuário são visíveis; editar e encerrar exigem {@code ACTIVE}. Mexer na agenda nunca apaga doses passadas
 * (tomadas ou esquecidas): só as pendentes futuras são trocadas.
 */
@Service
public class TreatmentService {

    private static final Logger log = LoggerFactory.getLogger(TreatmentService.class);

    static final int MAX_DURATION_YEARS = 1;
    static final String NOT_FOUND = "Tratamento não encontrado.";
    static final String NOT_ACTIVE = "Este tratamento já foi encerrado e não pode ser alterado.";
    static final String TOO_LONG = "O tratamento pode durar no máximo 1 ano.";
    static final String END_BEFORE_START = "A data de término não pode ser antes da data de início.";
    static final String NO_DOSES = "Com essas datas e horários nenhuma dose ficaria agendada. Confira a data de término e os horários.";
    static final String INTERVAL_FIELD_MISMATCH = "O intervalo e o horário da primeira dose só valem para tratamento \"a cada X horas\".";
    static final String TIMES_FIELD_MISMATCH = "Os horários só valem para tratamento de \"horários fixos\".";
    static final String TIMES_REQUIRED = "Informe pelo menos um horário.";

    private final TreatmentRepository treatmentRepository;
    private final DoseRepository doseRepository;
    private final MedicationRepository medicationRepository;
    private final MedicationService medicationService;
    private final UserRepository userRepository;
    private final DoseScheduler doseScheduler;
    private final Clock clock;

    public TreatmentService(
            TreatmentRepository treatmentRepository,
            DoseRepository doseRepository,
            MedicationRepository medicationRepository,
            MedicationService medicationService,
            UserRepository userRepository,
            DoseScheduler doseScheduler,
            Clock clock) {
        this.treatmentRepository = treatmentRepository;
        this.doseRepository = doseRepository;
        this.medicationRepository = medicationRepository;
        this.medicationService = medicationService;
        this.userRepository = userRepository;
        this.doseScheduler = doseScheduler;
        this.clock = clock;
    }

    public List<TreatmentDTOResponse> list(Integer userId) {
        return treatmentRepository.findAllByUserIdAndStatusInOrderByStartDateAscIdAsc(userId, TreatmentStatus.VISIBLE)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public TreatmentDTOResponse get(Integer treatmentId, Integer userId) {
        return toResponse(findVisible(treatmentId, userId));
    }

    /**
     * Cria o tratamento e as doses de agora em diante.
     *
     * @throws ResourceNotFoundException se o medicamento não existir, estiver excluído ou for de outro usuário
     * @throws BusinessRuleException se durar mais de 1 ano ou se nenhuma dose ficar agendada
     */
    @Transactional
    public TreatmentDTOResponse create(Integer userId, TreatmentDTORequest request) {
        Medication medication = medicationRepository.findByIdAndUserIdAndStatus(request.medicationId(), userId, MedicationStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Medicamento não encontrado."));

        Treatment treatment = new Treatment();
        treatment.setUser(userRepository.getReferenceById(userId));
        treatment.setMedication(medication);
        treatment.setName(nameOrMedicationName(request.name(), medication));
        treatment.setDosage(request.dosage());
        treatment.setInstructions(trimToNull(request.instructions()));
        treatment.setStartDate(request.startDate());
        treatment.setEndDate(request.endDate());
        treatment.setFrequencyType(request.frequencyType());
        treatment.setIntervalHours(request.intervalHours());
        treatment.setFirstDoseTime(request.firstDoseTime());
        treatment.setTimes(normalize(request.times()));
        treatment.setAlertType(request.alertType() != null ? request.alertType() : AlertType.PUSH_NOTIFICATION);
        applyFrequencyDefaults(treatment);
        checkDuration(treatment);

        List<LocalDateTime> schedule = doseScheduler.schedule(treatment);
        if (schedule.isEmpty()) {
            throw new BusinessRuleException(NO_DOSES);
        }

        Treatment saved = treatmentRepository.save(treatment);
        doseRepository.saveAll(newDoses(saved, schedule));
        log.info("[TRATAMENTO] - Tratamento criado | treatmentId={} medicationId={} doses={}",
                saved.getId(), medication.getId(), schedule.size());
        return toResponse(saved);
    }

    /**
     * Atualização parcial. Se datas, frequência, intervalo ou horários mudarem, as doses pendentes futuras
     * são trocadas pelas da nova agenda. O alerta vale para todas as doses do tratamento.
     *
     * @throws BusinessRuleException se o tratamento não estiver ativo, se um campo não combinar com a frequência,
     *                               se o término ficar antes do início, se passar de 1 ano ou se nenhuma dose ficar agendada
     */
    @Transactional
    public TreatmentDTOResponse update(Integer treatmentId, Integer userId, TreatmentUpdateDTORequest request) {
        Treatment treatment = findActive(treatmentId, userId);

        if (request.name() != null) {
            treatment.setName(nameOrMedicationName(request.name(), treatment.getMedication()));
        }
        if (request.dosage() != null) {
            treatment.setDosage(request.dosage());
        }
        if (request.instructions() != null) {
            treatment.setInstructions(trimToNull(request.instructions()));
        }

        boolean scheduleChanged = applyScheduleChanges(treatment, request);

        if (request.alertType() != null) {
            treatment.setAlertType(request.alertType());
        }

        if (scheduleChanged) {
            if (treatment.getEndDate().isBefore(treatment.getStartDate())) {
                throw new BusinessRuleException(END_BEFORE_START);
            }
            checkDuration(treatment);
            replaceFutureDoses(treatment, LocalDateTime.now(clock));
        } else {
            log.debug("[TRATAMENTO] - Tratamento atualizado | treatmentId={}", treatmentId);
        }

        return toResponse(treatmentRepository.save(treatment));
    }

    /** Exclusão lógica. As doses passadas e o histórico ficam; as pendentes futuras são apagadas. */
    @Transactional
    public void delete(Integer treatmentId, Integer userId) {
        Treatment treatment = findVisible(treatmentId, userId);
        int removed = 0;
        if (treatment.getStatus() == TreatmentStatus.ACTIVE) {
            removed = deleteFutureDoses(treatment, LocalDateTime.now(clock));
        }
        treatment.setStatus(TreatmentStatus.INACTIVE);
        treatmentRepository.save(treatment);
        log.info("[TRATAMENTO] - Tratamento excluído | treatmentId={} futureDosesRemoved={}", treatmentId, removed);
    }

    /**
     * Encerra antes do fim: apaga as doses pendentes futuras e marca {@code COMPLETED}.
     *
     * @throws BusinessRuleException se o tratamento já estiver encerrado
     */
    @Transactional
    public void complete(Integer treatmentId, Integer userId) {
        Treatment treatment = findActive(treatmentId, userId);
        int removed = deleteFutureDoses(treatment, LocalDateTime.now(clock));
        treatment.setStatus(TreatmentStatus.COMPLETED);
        treatmentRepository.save(treatment);
        log.info("[TRATAMENTO] - Tratamento encerrado | treatmentId={} futureDosesRemoved={}", treatmentId, removed);
    }

    /** Chamado ao tomar uma dose: encerra o tratamento ativo que não tem mais dose pendente daqui em diante. */
    @Transactional
    public void completeIfNoUpcomingDoses(Treatment treatment) {
        if (treatment.getStatus() != TreatmentStatus.ACTIVE) {
            return;
        }
        long upcoming = doseRepository.countByTreatmentIdAndStatusAndScheduledAtGreaterThanEqual(
                treatment.getId(), DoseStatus.PENDING, LocalDateTime.now(clock));
        if (upcoming == 0) {
            treatment.setStatus(TreatmentStatus.COMPLETED);
            treatmentRepository.save(treatment);
            log.info("[TRATAMENTO] - Tratamento encerrado após a última dose | treatmentId={}", treatment.getId());
        }
    }

    /**
     * Aplica os campos do cronograma; a troca de frequência limpa os campos da frequência anterior.
     *
     * @return se a agenda mudou
     */
    private boolean applyScheduleChanges(Treatment treatment, TreatmentUpdateDTORequest request) {
        boolean changed = false;

        if (request.startDate() != null && !request.startDate().equals(treatment.getStartDate())) {
            treatment.setStartDate(request.startDate());
            changed = true;
        }
        if (request.endDate() != null && !request.endDate().equals(treatment.getEndDate())) {
            treatment.setEndDate(request.endDate());
            changed = true;
        }
        if (request.frequencyType() != null && request.frequencyType() != treatment.getFrequencyType()) {
            treatment.setFrequencyType(request.frequencyType());
            treatment.setIntervalHours(null);
            treatment.setFirstDoseTime(null);
            treatment.setTimes(null);
            changed = true;
        }

        boolean interval = treatment.getFrequencyType() == FrequencyType.INTERVAL;
        if ((request.intervalHours() != null || request.firstDoseTime() != null) && !interval) {
            throw new BusinessRuleException(INTERVAL_FIELD_MISMATCH);
        }
        if (request.times() != null && interval) {
            throw new BusinessRuleException(TIMES_FIELD_MISMATCH);
        }

        if (request.intervalHours() != null && !request.intervalHours().equals(treatment.getIntervalHours())) {
            treatment.setIntervalHours(request.intervalHours());
            changed = true;
        }
        if (request.firstDoseTime() != null && !request.firstDoseTime().equals(treatment.getFirstDoseTime())) {
            treatment.setFirstDoseTime(request.firstDoseTime());
            changed = true;
        }
        if (request.times() != null) {
            List<LocalTime> times = normalize(request.times());
            if (times.isEmpty()) {
                throw new BusinessRuleException(TIMES_REQUIRED);
            }
            if (!times.equals(treatment.getTimes())) {
                treatment.setTimes(times);
                changed = true;
            }
        }

        applyFrequencyDefaults(treatment);
        return changed;
    }

    /** Troca as pendentes futuras pela nova agenda, sem duplicar horário de dose futura que já foi tomada. */
    private void replaceFutureDoses(Treatment treatment, LocalDateTime now) {
        int removed = deleteFutureDoses(treatment, now);
        Set<LocalDateTime> kept = new HashSet<>(doseRepository.findTimesByTreatmentIdAfter(treatment.getId(), now));
        List<LocalDateTime> schedule = doseScheduler.schedule(treatment).stream()
                .filter(time -> !kept.contains(time))
                .toList();
        if (schedule.isEmpty()) {
            throw new BusinessRuleException(NO_DOSES);
        }
        doseRepository.saveAll(newDoses(treatment, schedule));
        log.info("[TRATAMENTO] - Agenda do tratamento alterada | treatmentId={} removed={} created={}",
                treatment.getId(), removed, schedule.size());
    }

    private int deleteFutureDoses(Treatment treatment, LocalDateTime now) {
        return doseRepository.deleteByTreatmentIdAndStatusAfter(treatment.getId(), DoseStatus.PENDING, now);
    }

    private static List<Dose> newDoses(Treatment treatment, List<LocalDateTime> schedule) {
        return schedule.stream().map(time -> {
            Dose dose = new Dose();
            dose.setTreatment(treatment);
            dose.setUser(treatment.getUser());
            dose.setScheduledAt(time);
            dose.setStatus(DoseStatus.PENDING);
            return dose;
        }).toList();
    }

    private static void applyFrequencyDefaults(Treatment treatment) {
        if (treatment.getFrequencyType() == FrequencyType.INTERVAL && treatment.getFirstDoseTime() == null) {
            treatment.setFirstDoseTime(DoseScheduler.DEFAULT_FIRST_DOSE_TIME);
        }
    }

    private static void checkDuration(Treatment treatment) {
        if (treatment.getEndDate().isAfter(treatment.getStartDate().plusYears(MAX_DURATION_YEARS))) {
            throw new BusinessRuleException(TOO_LONG);
        }
    }

    /** Horários sem repetição e em ordem; {@code null} continua {@code null}. */
    private static List<LocalTime> normalize(List<LocalTime> times) {
        if (times == null) {
            return null;
        }
        return times.stream().filter(Objects::nonNull).distinct().sorted().toList();
    }

    private static String nameOrMedicationName(String name, Medication medication) {
        return name == null || name.isBlank() ? medication.getName() : name.trim();
    }

    private TreatmentDTOResponse toResponse(Treatment treatment) {
        return TreatmentDTOResponse.of(treatment, medicationService.toSummary(treatment.getMedication()));
    }

    /** @throws ResourceNotFoundException se o tratamento não existir, estiver excluído ou for de outro usuário */
    public Treatment findVisible(Integer treatmentId, Integer userId) {
        return treatmentRepository.findByIdAndUserIdAndStatusIn(treatmentId, userId, TreatmentStatus.VISIBLE)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }

    private Treatment findActive(Integer treatmentId, Integer userId) {
        Treatment treatment = findVisible(treatmentId, userId);
        if (treatment.getStatus() != TreatmentStatus.ACTIVE) {
            throw new BusinessRuleException(NOT_ACTIVE);
        }
        return treatment;
    }
}
