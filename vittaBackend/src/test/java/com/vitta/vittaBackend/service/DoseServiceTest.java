package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.config.ClockConfig;
import com.vitta.vittaBackend.dto.request.dose.DoseTakeDTORequest;
import com.vitta.vittaBackend.dto.response.dose.DoseDTOResponse;
import com.vitta.vittaBackend.entity.Dose;
import com.vitta.vittaBackend.entity.DoseLog;
import com.vitta.vittaBackend.entity.Medication;
import com.vitta.vittaBackend.entity.Treatment;
import com.vitta.vittaBackend.entity.User;
import com.vitta.vittaBackend.enums.AlertType;
import com.vitta.vittaBackend.enums.dose.DoseStatus;
import com.vitta.vittaBackend.enums.treatment.TreatmentStatus;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.repository.DoseRepository;
import com.vitta.vittaBackend.repository.TreatmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.vitta.vittaBackend.service.DoseSchedulerTest.CLOCK;
import static com.vitta.vittaBackend.service.DoseSchedulerTest.NOW;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoseServiceTest {

    private static final Integer USER_ID = 1;
    private static final Integer TREATMENT_ID = 100;
    private static final Integer DOSE_ID = 500;
    private static final LocalDate TODAY = NOW.toLocalDate();

    @Mock
    private DoseRepository doseRepository;

    @Mock
    private TreatmentRepository treatmentRepository;

    @Mock
    private TreatmentService treatmentService;

    @Mock
    private MedicationService medicationService;

    private DoseService doseService;
    private User user;
    private Treatment treatment;

    @BeforeEach
    void setUp() {
        doseService = new DoseService(doseRepository, treatmentRepository, treatmentService, medicationService, CLOCK);

        user = new User();
        user.setId(USER_ID);

        Medication medication = new Medication();
        medication.setId(10);
        medication.setName("Losartana");

        treatment = new Treatment();
        treatment.setId(TREATMENT_ID);
        treatment.setName("Pressão");
        treatment.setDosage(new BigDecimal("1.5"));
        treatment.setAlertType(AlertType.ALARM);
        treatment.setStatus(TreatmentStatus.ACTIVE);
        treatment.setUser(user);
        treatment.setMedication(medication);
    }

    private Dose dose(Integer id, LocalDateTime scheduledAt, DoseStatus status) {
        Dose dose = new Dose();
        dose.setId(id);
        dose.setScheduledAt(scheduledAt);
        dose.setStatus(status);
        dose.setTreatment(treatment);
        dose.setUser(user);
        return dose;
    }

    private Dose givenDoseFound(LocalDateTime scheduledAt, DoseStatus status) {
        Dose dose = dose(DOSE_ID, scheduledAt, status);
        when(doseRepository.findByIdAndUserIdAndTreatmentStatusIn(DOSE_ID, USER_ID, TreatmentService.VISIBLE)).thenReturn(Optional.of(dose));
        return dose;
    }

    private void givenSaveReturnsArgument() {
        when(doseRepository.save(any(Dose.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Lista o período com os dois dias inclusos")
    void shouldListPeriodWithBothDaysIncluded() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2027, 1, 31);
        when(doseRepository.findAllOfUserBetween(USER_ID, TreatmentService.VISIBLE, from.atStartOfDay(), LocalDate.of(2027, 2, 1).atStartOfDay()))
                .thenReturn(List.of(dose(1, NOW.plusHours(1), DoseStatus.PENDING)));

        List<DoseDTOResponse> doses = doseService.list(USER_ID, from, to);

        assertEquals(1, doses.size());
        assertEquals(AlertType.ALARM, doses.get(0).treatment().alertType());
    }

    @Test
    @DisplayName("Período acima de 62 dias é recusado")
    void shouldRejectPeriodLongerThan62Days() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> doseService.list(USER_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 1)));

        assertEquals(PeriodValidation.TOO_LONG, ex.getMessage());
        verifyNoInteractions(doseRepository);
    }

    @Test
    @DisplayName("Data final antes da inicial é recusada")
    void shouldRejectInvertedPeriod() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> doseService.list(USER_ID, TODAY, TODAY.minusDays(1)));

        assertEquals(PeriodValidation.INVERTED, ex.getMessage());
        verifyNoInteractions(doseRepository);
    }

    @Test
    @DisplayName("Dose pendente há mais de 2 horas aparece como MISSED; as outras mantêm o status")
    void shouldShowMissedOnlyForPendingDosesOlderThanTwoHours() {
        when(doseRepository.findAllOfUserBetween(any(), any(), any(), any())).thenReturn(List.of(
                dose(1, NOW.minusHours(3), DoseStatus.PENDING),
                dose(2, NOW.minusHours(2), DoseStatus.PENDING),
                dose(3, NOW.minusHours(5), DoseStatus.TAKEN),
                dose(4, NOW.plusHours(4), DoseStatus.PENDING)));

        List<DoseStatus> statuses = doseService.list(USER_ID, TODAY, TODAY).stream().map(DoseDTOResponse::status).toList();

        assertEquals(List.of(DoseStatus.MISSED, DoseStatus.PENDING, DoseStatus.TAKEN, DoseStatus.PENDING), statuses);
    }

    @Test
    @DisplayName("Dose de outro usuário ou de tratamento excluído não é encontrada")
    void shouldNotFindDoseOutsideVisibleTreatments() {
        when(doseRepository.findByIdAndUserIdAndTreatmentStatusIn(DOSE_ID, USER_ID, TreatmentService.VISIBLE)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () -> doseService.get(DOSE_ID, USER_ID));

        assertEquals(DoseService.NOT_FOUND, ex.getMessage());
    }

    @Test
    @DisplayName("Doses de tratamento inexistente, excluído ou de outro usuário dão 404")
    void shouldRejectDosesOfInvisibleTreatment() {
        when(treatmentRepository.findByIdAndUserIdAndStatusIn(TREATMENT_ID, USER_ID, TreatmentService.VISIBLE)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> doseService.listByTreatment(TREATMENT_ID, USER_ID));
        verifyNoInteractions(doseRepository);
    }

    @Test
    @DisplayName("Lista as doses do tratamento do usuário")
    void shouldListDosesOfTreatment() {
        when(treatmentRepository.findByIdAndUserIdAndStatusIn(TREATMENT_ID, USER_ID, TreatmentService.VISIBLE)).thenReturn(Optional.of(treatment));
        when(doseRepository.findAllByTreatmentIdOrdered(TREATMENT_ID)).thenReturn(List.of(
                dose(1, NOW.minusDays(1), DoseStatus.TAKEN), dose(2, NOW.plusHours(1), DoseStatus.PENDING)));

        List<DoseDTOResponse> doses = doseService.listByTreatment(TREATMENT_ID, USER_ID);

        assertEquals(List.of(1, 2), doses.stream().map(DoseDTOResponse::id).toList());
    }

    @Test
    @DisplayName("Tomar dose grava a hora do servidor, a dose do tratamento e encerra o tratamento se era a última")
    void shouldTakeDoseWithServerTimeAndTreatmentDosage() {
        Dose dose = givenDoseFound(NOW.minusMinutes(10), DoseStatus.PENDING);
        givenSaveReturnsArgument();

        DoseDTOResponse response = doseService.take(DOSE_ID, USER_ID, null);

        DoseLog log = dose.getDoseLog();
        assertEquals(DoseStatus.TAKEN, dose.getStatus());
        assertEquals(NOW, log.getTakenAt());
        assertEquals(new BigDecimal("1.5"), log.getTakenDose());
        assertNull(log.getNotes());
        assertSame(dose, log.getDose());
        assertSame(user, log.getUser());
        assertEquals(DoseStatus.TAKEN, response.status());
        assertNotNull(response.log());
        verify(treatmentService).completeIfNoUpcomingDoses(treatment);
    }

    @Test
    @DisplayName("A hora da tomada é gravada sem frações de segundo")
    void shouldTruncateTakenAtToSeconds() {
        Clock clockWithNanos = Clock.fixed(NOW.plusNanos(520_408_600).atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        doseService = new DoseService(doseRepository, treatmentRepository, treatmentService, medicationService, clockWithNanos);
        Dose dose = givenDoseFound(NOW, DoseStatus.PENDING);
        givenSaveReturnsArgument();

        DoseDTOResponse response = doseService.take(DOSE_ID, USER_ID, null);

        assertEquals(NOW, dose.getDoseLog().getTakenAt());
        assertEquals(NOW, response.log().takenAt());
    }

    @Test
    @DisplayName("Tomar dose usa a quantidade e a observação enviadas, sem espaços nas pontas")
    void shouldTakeDoseWithGivenAmountAndNotes() {
        Dose dose = givenDoseFound(NOW, DoseStatus.PENDING);
        givenSaveReturnsArgument();

        doseService.take(DOSE_ID, USER_ID, new DoseTakeDTORequest(new BigDecimal("2"), "  Depois do almoço "));

        assertEquals(new BigDecimal("2"), dose.getDoseLog().getTakenDose());
        assertEquals("Depois do almoço", dose.getDoseLog().getNotes());
    }

    @Test
    @DisplayName("Observação em branco fica vazia")
    void shouldStoreBlankNotesAsNull() {
        Dose dose = givenDoseFound(NOW, DoseStatus.PENDING);
        givenSaveReturnsArgument();

        doseService.take(DOSE_ID, USER_ID, new DoseTakeDTORequest(null, "   "));

        assertNull(dose.getDoseLog().getNotes());
        assertEquals(new BigDecimal("1.5"), dose.getDoseLog().getTakenDose());
    }

    @Test
    @DisplayName("Dose esquecida de dias atrás ainda pode ser tomada")
    void shouldTakeMissedDose() {
        Dose dose = givenDoseFound(NOW.minusDays(2), DoseStatus.PENDING);
        givenSaveReturnsArgument();

        doseService.take(DOSE_ID, USER_ID, null);

        assertEquals(DoseStatus.TAKEN, dose.getStatus());
    }

    @Test
    @DisplayName("Dose pode ser tomada a partir de 2 horas antes do horário")
    void shouldTakeDoseTwoHoursEarly() {
        Dose dose = givenDoseFound(NOW.plusHours(2), DoseStatus.PENDING);
        givenSaveReturnsArgument();

        doseService.take(DOSE_ID, USER_ID, null);

        assertEquals(DoseStatus.TAKEN, dose.getStatus());
    }

    @Test
    @DisplayName("Dose com mais de 2 horas pela frente não pode ser tomada")
    void shouldRejectTakingTooEarly() {
        Dose dose = givenDoseFound(NOW.plusHours(2).plusMinutes(1), DoseStatus.PENDING);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> doseService.take(DOSE_ID, USER_ID, null));

        assertEquals(DoseService.TOO_EARLY, ex.getMessage());
        assertEquals(DoseStatus.PENDING, dose.getStatus());
        verify(doseRepository, never()).save(any());
        verifyNoInteractions(treatmentService);
    }

    @Test
    @DisplayName("Dose já tomada não pode ser tomada de novo")
    void shouldRejectTakingTwice() {
        givenDoseFound(NOW.minusHours(1), DoseStatus.TAKEN);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> doseService.take(DOSE_ID, USER_ID, null));

        assertEquals(DoseService.ALREADY_TAKEN, ex.getMessage());
        verify(doseRepository, never()).save(any());
    }

    @Test
    @DisplayName("Tomar dose inexistente ou de outro usuário dá 404")
    void shouldNotTakeUnknownDose() {
        when(doseRepository.findByIdAndUserIdAndTreatmentStatusIn(DOSE_ID, USER_ID, TreatmentService.VISIBLE)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> doseService.take(DOSE_ID, USER_ID, null));
        verifyNoInteractions(treatmentService);
    }
}
