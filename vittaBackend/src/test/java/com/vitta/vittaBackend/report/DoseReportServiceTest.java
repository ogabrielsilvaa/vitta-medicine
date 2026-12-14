package com.vitta.vittaBackend.report;

import com.vitta.vittaBackend.dose.Dose;
import com.vitta.vittaBackend.dose.DoseRepository;
import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.doselog.DoseLog;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.medication.Medication;
import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static com.vitta.vittaBackend.shared.TestClock.CLOCK;
import static com.vitta.vittaBackend.shared.TestClock.NOW;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoseReportServiceTest {

    private static final Integer USER_ID = 1;
    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);

    @Mock
    private DoseRepository doseRepository;

    @Mock
    private TreatmentRepository treatmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DoseReportPdfRenderer renderer;

    private DoseReportService service;
    private User user;
    private Treatment losartana;
    private Treatment insulina;
    private int nextId = 1;

    @BeforeEach
    void setUp() {
        service = new DoseReportService(doseRepository, treatmentRepository, userRepository, renderer, CLOCK);

        user = new User();
        user.setId(USER_ID);
        user.setName("Maria da Silva");

        losartana = treatment(10, "Losartana 50 mg", "Pressão", UnitOfMeasure.TABLETS, "1");
        insulina = treatment(20, "Insulina", null, UnitOfMeasure.UNITS, "10");
    }

    private Treatment treatment(int id, String medicationName, String name, UnitOfMeasure unit, String dosage) {
        Medication medication = new Medication();
        medication.setId(id);
        medication.setName(medicationName);
        medication.setUnitOfMeasure(unit);

        Treatment treatment = new Treatment();
        treatment.setId(id);
        treatment.setName(name != null ? name : medicationName);
        treatment.setDosage(new BigDecimal(dosage));
        treatment.setStatus(TreatmentStatus.ACTIVE);
        treatment.setFrequencyType(FrequencyType.INTERVAL);
        treatment.setIntervalHours(8);
        treatment.setEndDate(LocalDate.of(2027, 1, 14));
        treatment.setMedication(medication);
        treatment.setUser(user);
        return treatment;
    }

    private Dose pending(Treatment treatment, LocalDateTime scheduledAt) {
        Dose dose = new Dose();
        dose.setId(nextId++);
        dose.setScheduledAt(scheduledAt);
        dose.setStatus(DoseStatus.PENDING);
        dose.setTreatment(treatment);
        dose.setUser(user);
        return dose;
    }

    private Dose taken(Treatment treatment, LocalDateTime scheduledAt, LocalDateTime takenAt, String amount) {
        Dose dose = pending(treatment, scheduledAt);
        dose.setStatus(DoseStatus.TAKEN);
        DoseLog log = new DoseLog();
        log.setTakenAt(takenAt);
        log.setTakenDose(new BigDecimal(amount));
        log.setNotes("Depois do café");
        log.setDose(dose);
        dose.setDoseLog(log);
        return dose;
    }

    private void givenUserAndDoses(List<Dose> doses) {
        when(userRepository.findByIdAndStatus(USER_ID, UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(doseRepository.findAllOfUserBetween(USER_ID, TreatmentStatus.VISIBLE, FROM.atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(doses);
    }

    @Test
    @DisplayName("Conta tomadas, com atraso e esquecidas; futuras e as ainda no prazo de 2 horas ficam de fora")
    void shouldCountOnlyDueDoses() {
        givenUserAndDoses(List.of(
                taken(losartana, NOW.minusDays(1).withHour(8).withMinute(0), NOW.minusDays(1).withHour(8).withMinute(5), "1"),
                taken(losartana, NOW.minusDays(1).withHour(14).withMinute(0), NOW.minusDays(1).withHour(17).withMinute(0), "1"),
                pending(losartana, NOW.minusHours(3)),
                pending(losartana, NOW.minusMinutes(90)),
                taken(losartana, NOW.plusHours(1), NOW, "1"),
                pending(losartana, NOW.plusHours(8))));

        DoseReport report = service.build(USER_ID, FROM, TO);

        DoseReport.Totals totals = report.totals();
        assertEquals(4, totals.expected());
        assertEquals(3, totals.taken());
        assertEquals(1, totals.late());
        assertEquals(1, totals.missed());
        assertEquals(75, totals.adherencePercent());
    }

    @Test
    @DisplayName("Resumo por tratamento em ordem alfabética, com o nome do tratamento quando difere do medicamento")
    void shouldSummarizeByTreatment() {
        givenUserAndDoses(List.of(
                taken(losartana, NOW.minusDays(1), NOW.minusDays(1), "1"),
                pending(insulina, NOW.minusDays(1)),
                taken(insulina, NOW.minusHours(5), NOW.minusHours(5), "10")));

        DoseReport report = service.build(USER_ID, FROM, TO);

        assertEquals(List.of("Insulina", "Losartana 50 mg (Pressão)"),
                report.treatments().stream().map(DoseReport.TreatmentSummary::label).toList());
        DoseReport.TreatmentSummary insulin = report.treatments().get(0);
        assertEquals(2, insulin.totals().expected());
        assertEquals(50, insulin.totals().adherencePercent());
        assertEquals(UnitOfMeasure.UNITS, insulin.unit());
    }

    @Test
    @DisplayName("Doses agrupadas por dia; a tomada usa a quantidade registrada e a esquecida, a do tratamento")
    void shouldGroupEntriesByDay() {
        LocalDateTime yesterday8 = NOW.minusDays(1).withHour(8).withMinute(0);
        givenUserAndDoses(List.of(
                taken(losartana, yesterday8, yesterday8.plusMinutes(5), "1.5"),
                pending(losartana, yesterday8.plusHours(8)),
                taken(losartana, NOW.withHour(8).withMinute(0), NOW.withHour(8).withMinute(1), "1")));

        DoseReport report = service.build(USER_ID, FROM, TO);

        assertEquals(List.of(yesterday8.toLocalDate(), NOW.toLocalDate()), report.days().stream().map(DoseReport.Day::date).toList());
        List<DoseReport.Entry> first = report.days().get(0).entries();
        assertEquals(new BigDecimal("1.5"), first.get(0).dose());
        assertEquals(yesterday8.plusMinutes(5), first.get(0).takenAt());
        assertEquals("Depois do café", first.get(0).notes());
        assertNull(first.get(1).takenAt());
        assertEquals(new BigDecimal("1"), first.get(1).dose());
        assertEquals(LocalTime.of(16, 0), first.get(1).scheduledTime());
    }

    @Test
    @DisplayName("Medicamentos em uso: só tratamentos ativos, com os horários por extenso")
    void shouldListActiveTreatments() {
        losartana.setFrequencyType(FrequencyType.FIXED_TIMES);
        losartana.setIntervalHours(null);
        losartana.setTimes(List.of(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0)));
        givenUserAndDoses(List.of());
        when(treatmentRepository.findAllByUserIdAndStatusInOrderByStartDateAscIdAsc(USER_ID, List.of(TreatmentStatus.ACTIVE)))
                .thenReturn(List.of(losartana, insulina));

        DoseReport report = service.build(USER_ID, FROM, TO);

        assertEquals(List.of("A cada 8 horas", "Às 08:00, 14:00 e 20:00"),
                report.activeTreatments().stream().map(DoseReport.ActiveTreatment::schedule).toList());
        assertEquals(0, report.totals().expected());
        assertEquals("Maria da Silva", report.patientName());
        assertEquals(NOW, report.generatedAt());
    }

    @Test
    @DisplayName("Horários por extenso: um horário, dois horários e intervalo de 1 hora")
    void shouldDescribeSchedules() {
        losartana.setFrequencyType(FrequencyType.FIXED_TIMES);
        losartana.setTimes(List.of(LocalTime.of(8, 0)));
        assertEquals("Às 08:00", DoseReportService.schedule(losartana));

        losartana.setTimes(List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)));
        assertEquals("Às 08:00 e 20:00", DoseReportService.schedule(losartana));

        insulina.setIntervalHours(1);
        assertEquals("A cada 1 hora", DoseReportService.schedule(insulina));
    }

    @Test
    @DisplayName("Período acima de 62 dias é recusado antes de qualquer consulta")
    void shouldRejectPeriodLongerThan62Days() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.generatePdf(USER_ID, FROM, LocalDate.of(2027, 2, 1)));

        assertEquals(PeriodValidation.TOO_LONG, ex.getMessage());
        verifyNoInteractions(doseRepository, userRepository, renderer);
    }

    @Test
    @DisplayName("Gerar o PDF entrega os dados montados ao renderer")
    void shouldRenderBuiltReport() {
        givenUserAndDoses(List.of());
        when(renderer.render(any(DoseReport.class))).thenReturn(new byte[]{1});

        assertArrayEquals(new byte[]{1}, service.generatePdf(USER_ID, FROM, TO));
        verify(renderer).render(argThat(report -> report.from().equals(FROM) && report.to().equals(TO)));
    }
}
