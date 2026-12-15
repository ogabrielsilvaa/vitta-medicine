package com.vitta.vittaBackend.report;

import com.vitta.vittaBackend.dose.Dose;
import com.vitta.vittaBackend.dose.DoseRepository;
import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.report.support.DoseReport;
import com.vitta.vittaBackend.report.support.DoseReportPdfRenderer;
import com.vitta.vittaBackend.shared.PeriodValidation;
import com.vitta.vittaBackend.treatment.Treatment;
import com.vitta.vittaBackend.treatment.TreatmentRepository;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.UserRepository;
import com.vitta.vittaBackend.user.enums.UserStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Relatório de doses de um período: resumo de adesão por tratamento, doses dia a dia e medicamentos em uso.
 * Só entram doses que já deviam ter sido tomadas (tomadas ou esquecidas); futuras e as ainda no prazo ficam de fora.
 */
@Service
public class DoseReportService {

    private static final Logger log = LoggerFactory.getLogger(DoseReportService.class);

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final DoseRepository doseRepository;
    private final TreatmentRepository treatmentRepository;
    private final UserRepository userRepository;
    private final DoseReportPdfRenderer renderer;
    private final Clock clock;

    public DoseReportService(
            DoseRepository doseRepository,
            TreatmentRepository treatmentRepository,
            UserRepository userRepository,
            DoseReportPdfRenderer renderer,
            Clock clock) {
        this.doseRepository = doseRepository;
        this.treatmentRepository = treatmentRepository;
        this.userRepository = userRepository;
        this.renderer = renderer;
        this.clock = clock;
    }

    /** @throws com.vitta.vittaBackend.exception.BusinessRuleException se o período estiver invertido ou passar de 62 dias */
    public byte[] generatePdf(Integer userId, LocalDate from, LocalDate to) {
        long start = System.nanoTime();
        DoseReport report = build(userId, from, to);
        byte[] pdf = renderer.render(report);
        log.info("[RELATORIO] - Relatório gerado | from={} to={} doses={} durationMs={}",
                from, to, report.totals().expected(), (System.nanoTime() - start) / 1_000_000);
        return pdf;
    }

    DoseReport build(Integer userId, LocalDate from, LocalDate to) {
        PeriodValidation.check(from, to);
        User user = userRepository.findByIdAndStatus(userId, UserStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);

        List<Dose> doses = doseRepository.findAllOfUserBetween(
                        userId, TreatmentStatus.VISIBLE, from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                .stream()
                .filter(dose -> isDue(dose, now))
                .toList();

        return new DoseReport(
                user.getName(),
                from,
                to,
                now,
                totals(doses),
                treatmentSummaries(doses),
                days(doses),
                activeTreatments(userId));
    }

    /** Tomada, ou esquecida (pendente há mais de 2 horas). */
    private static boolean isDue(Dose dose, LocalDateTime now) {
        return dose.getStatus() == DoseStatus.TAKEN || dose.displayStatus(now) == DoseStatus.MISSED;
    }

    /** Tomada mais de 2 horas depois do horário (o mesmo limite que torna a dose esquecida). */
    private static boolean isLate(Dose dose) {
        return dose.getStatus() == DoseStatus.TAKEN
                && dose.getDoseLog().getTakenAt().isAfter(dose.getScheduledAt().plus(Dose.MISSED_AFTER));
    }

    private static DoseReport.Totals totals(List<Dose> doses) {
        int taken = (int) doses.stream().filter(dose -> dose.getStatus() == DoseStatus.TAKEN).count();
        int late = (int) doses.stream().filter(DoseReportService::isLate).count();
        return new DoseReport.Totals(doses.size(), taken, late, doses.size() - taken);
    }

    private static List<DoseReport.TreatmentSummary> treatmentSummaries(List<Dose> doses) {
        Map<Integer, List<Dose>> byTreatment = new LinkedHashMap<>();
        doses.forEach(dose -> byTreatment.computeIfAbsent(dose.getTreatment().getId(), id -> new ArrayList<>()).add(dose));
        return byTreatment.values().stream()
                .map(treatmentDoses -> {
                    Treatment treatment = treatmentDoses.get(0).getTreatment();
                    return new DoseReport.TreatmentSummary(
                            label(treatment), treatment.getDosage(), treatment.getMedication().getUnitOfMeasure(), totals(treatmentDoses));
                })
                .sorted(Comparator.comparing(DoseReport.TreatmentSummary::label, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static List<DoseReport.Day> days(List<Dose> doses) {
        Map<LocalDate, List<DoseReport.Entry>> byDay = new LinkedHashMap<>();
        for (Dose dose : doses) {
            Treatment treatment = dose.getTreatment();
            boolean taken = dose.getStatus() == DoseStatus.TAKEN;
            byDay.computeIfAbsent(dose.getScheduledAt().toLocalDate(), d -> new ArrayList<>()).add(new DoseReport.Entry(
                    dose.getScheduledAt().toLocalTime(),
                    label(treatment),
                    taken ? dose.getDoseLog().getTakenDose() : treatment.getDosage(),
                    treatment.getMedication().getUnitOfMeasure(),
                    taken ? dose.getDoseLog().getTakenAt() : null,
                    isLate(dose),
                    taken ? dose.getDoseLog().getNotes() : null));
        }
        return byDay.entrySet().stream()
                .map(e -> new DoseReport.Day(e.getKey(), e.getValue()))
                .toList();
    }

    private List<DoseReport.ActiveTreatment> activeTreatments(Integer userId) {
        return treatmentRepository.findAllByUserIdAndStatusInOrderByStartDateAscIdAsc(userId, List.of(TreatmentStatus.ACTIVE))
                .stream()
                .map(t -> new DoseReport.ActiveTreatment(
                        label(t), t.getDosage(), t.getMedication().getUnitOfMeasure(), schedule(t), t.getEndDate(), t.getInstructions()))
                .sorted(Comparator.comparing(DoseReport.ActiveTreatment::label, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Nome do medicamento, com o do tratamento entre parênteses quando for diferente. */
    static String label(Treatment treatment) {
        String medication = treatment.getMedication().getName();
        String name = treatment.getName();
        return name == null || name.equalsIgnoreCase(medication) ? medication : medication + " (" + name + ")";
    }

    static String schedule(Treatment treatment) {
        if (treatment.getFrequencyType() == FrequencyType.INTERVAL) {
            int hours = treatment.getIntervalHours();
            return "A cada " + hours + (hours == 1 ? " hora" : " horas");
        }
        List<String> times = treatment.getTimes().stream().map(time -> time.format(TIME)).toList();
        if (times.size() == 1) {
            return "Às " + times.get(0);
        }
        return "Às " + String.join(", ", times.subList(0, times.size() - 1)) + " e " + times.get(times.size() - 1);
    }
}
