package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.dto.response.doselog.DoseLogDTOResponse;
import com.vitta.vittaBackend.entity.Dose;
import com.vitta.vittaBackend.entity.DoseLog;
import com.vitta.vittaBackend.entity.Medication;
import com.vitta.vittaBackend.entity.Treatment;
import com.vitta.vittaBackend.entity.User;
import com.vitta.vittaBackend.enums.dose.DoseStatus;
import com.vitta.vittaBackend.enums.treatment.TreatmentStatus;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.repository.DoseLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static com.vitta.vittaBackend.service.DoseSchedulerTest.CLOCK;
import static com.vitta.vittaBackend.service.DoseSchedulerTest.NOW;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoseLogServiceTest {

    private static final Integer USER_ID = 1;
    private static final Integer LOG_ID = 900;

    @Mock
    private DoseLogRepository doseLogRepository;

    @Mock
    private MedicationService medicationService;

    private DoseLogService doseLogService;
    private DoseLog log;

    @BeforeEach
    void setUp() {
        doseLogService = new DoseLogService(doseLogRepository, medicationService, CLOCK);

        User user = new User();
        user.setId(USER_ID);

        Medication medication = new Medication();
        medication.setId(10);
        medication.setName("Losartana");

        Treatment treatment = new Treatment();
        treatment.setId(100);
        treatment.setName("Pressão");
        treatment.setDosage(new BigDecimal("1"));
        treatment.setStatus(TreatmentStatus.ACTIVE);
        treatment.setUser(user);
        treatment.setMedication(medication);

        Dose dose = new Dose();
        dose.setId(500);
        dose.setScheduledAt(NOW.minusMinutes(30));
        dose.setStatus(DoseStatus.TAKEN);
        dose.setTreatment(treatment);
        dose.setUser(user);

        log = new DoseLog();
        log.setId(LOG_ID);
        log.setTakenAt(NOW);
        log.setTakenDose(new BigDecimal("1.50"));
        log.setNotes("Depois do café");
        log.setDose(dose);
        log.setUser(user);
        dose.setDoseLog(log);
    }

    @Test
    @DisplayName("Lista o período com os dois dias inclusos, só de tratamentos visíveis")
    void shouldListPeriodWithBothDaysIncluded() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        when(doseLogRepository.findAllOfUserBetween(USER_ID, TreatmentService.VISIBLE, from.atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(List.of(log));

        List<DoseLogDTOResponse> logs = doseLogService.list(USER_ID, from, to);

        assertEquals(1, logs.size());
        DoseLogDTOResponse response = logs.get(0);
        assertEquals(LOG_ID, response.id());
        assertEquals(NOW, response.takenAt());
        assertEquals(500, response.dose().id());
        assertEquals("Pressão", response.treatment().name());
    }

    @Test
    @DisplayName("Período acima de 62 dias é recusado")
    void shouldRejectPeriodLongerThan62Days() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> doseLogService.list(USER_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 1)));

        assertEquals(PeriodValidation.TOO_LONG, ex.getMessage());
        verifyNoInteractions(doseLogRepository);
    }

    @Test
    @DisplayName("Data final antes da inicial é recusada")
    void shouldRejectInvertedPeriod() {
        LocalDate today = NOW.toLocalDate();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> doseLogService.list(USER_ID, today, today.minusDays(1)));

        assertEquals(PeriodValidation.INVERTED, ex.getMessage());
        verifyNoInteractions(doseLogRepository);
    }

    @Test
    @DisplayName("Busca um registro do usuário")
    void shouldGetLog() {
        when(doseLogRepository.findVisible(LOG_ID, USER_ID, TreatmentService.VISIBLE)).thenReturn(Optional.of(log));

        DoseLogDTOResponse response = doseLogService.get(LOG_ID, USER_ID);

        assertEquals(new BigDecimal("1.50"), response.takenDose());
        assertEquals("Depois do café", response.notes());
    }

    @Test
    @DisplayName("Registro inexistente, de outro usuário ou de tratamento excluído dá 404")
    void shouldThrowNotFoundWhenLogIsNotVisible() {
        when(doseLogRepository.findVisible(LOG_ID, USER_ID, TreatmentService.VISIBLE)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () -> doseLogService.get(LOG_ID, USER_ID));

        assertEquals(DoseLogService.NOT_FOUND, ex.getMessage());
    }

    @Test
    @DisplayName("PDF do mês atual busca do dia 1 ao início do mês seguinte")
    void shouldGenerateMonthlyPdfForCurrentMonth() {
        when(doseLogRepository.findAllOfUserBetween(USER_ID, TreatmentService.VISIBLE,
                LocalDate.of(2026, 12, 1).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(List.of(log));

        byte[] pdf = doseLogService.generateMonthlyPdf(USER_ID);

        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
    }

    @Test
    @DisplayName("PDF sem registros no mês é gerado com aviso")
    void shouldGenerateEmptyMonthlyPdf() {
        when(doseLogRepository.findAllOfUserBetween(eq(USER_ID), eq(TreatmentService.VISIBLE), any(), any())).thenReturn(List.of());

        byte[] pdf = doseLogService.generateMonthlyPdf(USER_ID);

        assertTrue(pdf.length > 0);
    }
}
