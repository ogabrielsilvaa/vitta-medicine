package com.vitta.vittaBackend.treatment;

import com.vitta.vittaBackend.dose.Dose;
import com.vitta.vittaBackend.dose.DoseRepository;
import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.exception.BusinessRuleException;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.medication.Medication;
import com.vitta.vittaBackend.medication.MedicationService;
import com.vitta.vittaBackend.medication.dto.MedicationSummaryDTOResponse;
import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import com.vitta.vittaBackend.treatment.dto.TreatmentDTORequest;
import com.vitta.vittaBackend.treatment.dto.TreatmentDTOResponse;
import com.vitta.vittaBackend.treatment.dto.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.treatment.dto.TreatmentUpdateDTORequest;
import com.vitta.vittaBackend.treatment.enums.AlertType;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import com.vitta.vittaBackend.treatment.support.DoseScheduler;
import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TreatmentServiceTest {

    private static final Integer USER_ID = 1;
    private static final Integer MEDICATION_ID = 10;
    private static final Integer TREATMENT_ID = 100;
    private static final LocalDate TODAY = NOW.toLocalDate();

    @Mock
    private TreatmentRepository treatmentRepository;

    @Mock
    private DoseRepository doseRepository;

    @Mock
    private MedicationService medicationService;

    @Mock
    private UserRepository userRepository;

    @Captor
    private ArgumentCaptor<List<Dose>> dosesCaptor;

    private TreatmentService treatmentService;
    private User user;
    private Medication medication;
    private Treatment treatment;

    @BeforeEach
    void setUp() {
        treatmentService = new TreatmentService(treatmentRepository, doseRepository,
                medicationService, userRepository, new DoseScheduler(CLOCK), CLOCK);

        user = new User();
        user.setId(USER_ID);

        medication = new Medication();
        medication.setId(MEDICATION_ID);
        medication.setName("Losartana");
        medication.setUnitOfMeasure(UnitOfMeasure.TABLETS);
        medication.setUser(user);

        treatment = new Treatment();
        treatment.setId(TREATMENT_ID);
        treatment.setName("Pressão");
        treatment.setDosage(BigDecimal.ONE);
        treatment.setStartDate(TODAY);
        treatment.setEndDate(TODAY.plusDays(2));
        treatment.setFrequencyType(FrequencyType.INTERVAL);
        treatment.setIntervalHours(12);
        treatment.setFirstDoseTime(LocalTime.of(8, 0));
        treatment.setAlertType(AlertType.PUSH_NOTIFICATION);
        treatment.setUser(user);
        treatment.setMedication(medication);
    }

    private static TreatmentDTORequest createRequest(String name, LocalDate start, LocalDate end, FrequencyType type,
                                                     Integer hours, LocalTime firstDose, List<LocalTime> times, AlertType alert) {
        return new TreatmentDTORequest(MEDICATION_ID, name, BigDecimal.ONE, " Depois do café ", start, end, type, hours, firstDose, times, alert);
    }

    private static TreatmentUpdateDTORequest update(String name, LocalDate start, LocalDate end, FrequencyType type,
                                                    Integer hours, LocalTime firstDose, List<LocalTime> times, AlertType alert) {
        return new TreatmentUpdateDTORequest(name, null, null, start, end, type, hours, firstDose, times, alert);
    }

    private void givenActiveMedication() {
        when(medicationService.findActive(MEDICATION_ID, USER_ID)).thenReturn(medication);
    }

    private void givenTreatmentFound() {
        when(treatmentRepository.findByIdAndUserIdAndStatusIn(TREATMENT_ID, USER_ID, TreatmentStatus.VISIBLE)).thenReturn(Optional.of(treatment));
    }

    private void givenSaveReturnsArgument() {
        when(treatmentRepository.save(any(Treatment.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private List<LocalDateTime> savedDoseTimes() {
        verify(doseRepository).saveAll(dosesCaptor.capture());
        return dosesCaptor.getValue().stream().map(Dose::getScheduledAt).toList();
    }

    @Test
    @DisplayName("Deve listar só tratamentos ativos e encerrados do usuário")
    void shouldListVisibleTreatments() {
        when(treatmentRepository.findAllByUserIdAndStatusInOrderByStartDateAscIdAsc(USER_ID, TreatmentStatus.VISIBLE)).thenReturn(List.of(treatment));

        List<TreatmentDTOResponse> list = treatmentService.list(USER_ID);

        assertEquals(1, list.size());
        assertEquals("Pressão", list.get(0).name());
    }

    @Test
    @DisplayName("Resumo traz os dados do tratamento e o resumo do medicamento")
    void shouldSummarizeTreatmentWithMedication() {
        MedicationSummaryDTOResponse medicationSummary = MedicationSummaryDTOResponse.of(medication, "https://url/abc");
        when(medicationService.toSummary(medication)).thenReturn(medicationSummary);

        TreatmentSummaryDTOResponse summary = treatmentService.toSummary(treatment);

        assertEquals(TREATMENT_ID, summary.id());
        assertEquals("Pressão", summary.name());
        assertSame(medicationSummary, summary.medication());
    }

    @Test
    @DisplayName("Tratamento excluído, de outro usuário ou inexistente dá 404")
    void shouldThrowNotFoundWhenTreatmentIsNotVisible() {
        when(treatmentRepository.findByIdAndUserIdAndStatusIn(TREATMENT_ID, USER_ID, TreatmentStatus.VISIBLE)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class, () -> treatmentService.get(TREATMENT_ID, USER_ID));

        assertEquals("Tratamento não encontrado.", exception.getMessage());
    }

    @Test
    @DisplayName("Deve cadastrar com padrões (nome do medicamento, alerta push, primeira dose às 08:00) e gerar as doses de agora em diante")
    void shouldCreateWithDefaultsAndGenerateDoses() {
        givenActiveMedication();
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
        givenSaveReturnsArgument();

        TreatmentDTOResponse response = treatmentService.create(USER_ID,
                createRequest("  ", TODAY, TODAY.plusDays(1), FrequencyType.INTERVAL, 12, null, null, null));

        assertEquals("Losartana", response.name());
        assertEquals("Depois do café", response.instructions());
        assertEquals(AlertType.PUSH_NOTIFICATION, response.alertType());
        assertEquals(LocalTime.of(8, 0), response.firstDoseTime());
        assertEquals(TreatmentStatus.ACTIVE, response.status());
        assertEquals(List.of(TODAY.atTime(20, 0), TODAY.plusDays(1).atTime(8, 0), TODAY.plusDays(1).atTime(20, 0)), savedDoseTimes());
        dosesCaptor.getValue().forEach(dose -> {
            assertEquals(DoseStatus.PENDING, dose.getStatus());
            assertSame(user, dose.getUser());
        });
    }

    @Test
    @DisplayName("Horários fixos são gravados sem repetição e em ordem")
    void shouldNormalizeFixedTimes() {
        givenActiveMedication();
        givenSaveReturnsArgument();
        LocalDate tomorrow = TODAY.plusDays(1);

        TreatmentDTORequest request = createRequest("Pressão", tomorrow, tomorrow, FrequencyType.FIXED_TIMES, null, null,
                List.of(LocalTime.of(20, 0), LocalTime.of(8, 0), LocalTime.of(20, 0)), AlertType.ALARM);
        TreatmentDTOResponse response = treatmentService.create(USER_ID, request);

        assertEquals(List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)), response.times());
        assertNull(response.firstDoseTime());
        assertEquals(List.of(tomorrow.atTime(8, 0), tomorrow.atTime(20, 0)), savedDoseTimes());
    }

    @Test
    @DisplayName("Não deve cadastrar com medicamento excluído ou de outro usuário")
    void shouldRejectCreateWithUnknownMedication() {
        when(medicationService.findActive(MEDICATION_ID, USER_ID)).thenThrow(new ResourceNotFoundException("Medicamento não encontrado."));

        assertThrows(ResourceNotFoundException.class, () -> treatmentService.create(USER_ID,
                createRequest(null, TODAY, TODAY, FrequencyType.INTERVAL, 8, null, null, null)));

        verify(treatmentRepository, never()).save(any());
        verify(doseRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Não deve cadastrar tratamento de mais de 1 ano")
    void shouldRejectCreateLongerThanOneYear() {
        givenActiveMedication();

        BusinessRuleException exception = assertThrows(BusinessRuleException.class, () -> treatmentService.create(USER_ID,
                createRequest(null, TODAY, TODAY.plusYears(1).plusDays(1), FrequencyType.INTERVAL, 8, null, null, null)));

        assertEquals("O tratamento pode durar no máximo 1 ano.", exception.getMessage());
        verify(treatmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Não deve cadastrar quando nenhuma dose ficaria agendada (término no passado)")
    void shouldRejectCreateWithoutDoses() {
        givenActiveMedication();

        BusinessRuleException exception = assertThrows(BusinessRuleException.class, () -> treatmentService.create(USER_ID,
                createRequest(null, TODAY.minusDays(5), TODAY.minusDays(1), FrequencyType.INTERVAL, 8, null, null, null)));

        assertTrue(exception.getMessage().startsWith("Com essas datas e horários nenhuma dose ficaria agendada"));
        verify(treatmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Atualizar só nome, dose e instruções não mexe nas doses; nome em branco volta ao do medicamento")
    void shouldUpdateDetailsWithoutTouchingDoses() {
        givenTreatmentFound();
        givenSaveReturnsArgument();

        TreatmentDTOResponse response = treatmentService.update(TREATMENT_ID, USER_ID,
                new TreatmentUpdateDTORequest(" ", new BigDecimal("2.5"), " ", null, null, null, null, null, null, null));

        assertEquals("Losartana", response.name());
        assertEquals(new BigDecimal("2.5"), response.dosage());
        assertNull(response.instructions());
        verifyNoInteractions(doseRepository);
    }

    @Test
    @DisplayName("Mudar a agenda troca só as doses pendentes futuras, sem duplicar horário já tomado")
    void shouldReplaceFutureDosesWhenScheduleChanges() {
        givenTreatmentFound();
        givenSaveReturnsArgument();
        LocalDateTime alreadyTaken = TODAY.atTime(20, 0);
        when(doseRepository.findTimesByTreatmentIdAfter(TREATMENT_ID, NOW)).thenReturn(List.of(alreadyTaken));

        treatmentService.update(TREATMENT_ID, USER_ID, update(null, null, TODAY.plusDays(1), null, null, null, null, null));

        verify(doseRepository).deleteByTreatmentIdAndStatusAfter(TREATMENT_ID, DoseStatus.PENDING, NOW);
        assertEquals(List.of(TODAY.plusDays(1).atTime(8, 0), TODAY.plusDays(1).atTime(20, 0)), savedDoseTimes());
    }

    @Test
    @DisplayName("Trocar a frequência limpa os campos da anterior e gera as doses de novo")
    void shouldSwitchFrequencyAndClearOldFields() {
        givenTreatmentFound();
        givenSaveReturnsArgument();

        TreatmentDTOResponse response = treatmentService.update(TREATMENT_ID, USER_ID,
                update(null, null, null, FrequencyType.FIXED_TIMES, null, null, List.of(LocalTime.of(21, 0)), null));

        assertEquals(FrequencyType.FIXED_TIMES, response.frequencyType());
        assertNull(response.intervalHours());
        assertNull(response.firstDoseTime());
        assertEquals(List.of(TODAY.atTime(21, 0), TODAY.plusDays(1).atTime(21, 0), TODAY.plusDays(2).atTime(21, 0)), savedDoseTimes());
    }

    @Test
    @DisplayName("Mudar só o alerta altera o tratamento sem mexer nas doses")
    void shouldUpdateAlertWithoutTouchingDoses() {
        givenTreatmentFound();
        givenSaveReturnsArgument();

        TreatmentDTOResponse response = treatmentService.update(TREATMENT_ID, USER_ID, update(null, null, null, null, null, null, null, AlertType.ALARM));

        assertEquals(AlertType.ALARM, response.alertType());
        verifyNoInteractions(doseRepository);
    }

    @Test
    @DisplayName("Horários não podem ser enviados para tratamento por intervalo")
    void shouldRejectTimesForIntervalTreatment() {
        givenTreatmentFound();

        BusinessRuleException exception = assertThrows(BusinessRuleException.class, () -> treatmentService.update(TREATMENT_ID, USER_ID,
                update(null, null, null, null, null, null, List.of(LocalTime.of(9, 0)), null)));

        assertEquals("Os horários só valem para tratamento de \"horários fixos\".", exception.getMessage());
        verify(treatmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Término antes do início (somando o que já estava salvo) é recusado")
    void shouldRejectUpdateWithEndBeforeStart() {
        givenTreatmentFound();

        BusinessRuleException exception = assertThrows(BusinessRuleException.class, () -> treatmentService.update(TREATMENT_ID, USER_ID,
                update(null, TODAY.plusDays(5), null, null, null, null, null, null)));

        assertEquals("A data de término não pode ser antes da data de início.", exception.getMessage());
        verifyNoInteractions(doseRepository);
    }

    @Test
    @DisplayName("Tratamento encerrado não pode ser alterado")
    void shouldRejectUpdateOfCompletedTreatment() {
        treatment.setStatus(TreatmentStatus.COMPLETED);
        givenTreatmentFound();

        BusinessRuleException exception = assertThrows(BusinessRuleException.class,
                () -> treatmentService.update(TREATMENT_ID, USER_ID, update("Novo", null, null, null, null, null, null, null)));

        assertEquals("Este tratamento já foi encerrado e não pode ser alterado.", exception.getMessage());
        verify(treatmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Excluir tratamento ativo apaga as doses pendentes futuras e o deixa INACTIVE")
    void shouldDeleteActiveTreatment() {
        givenTreatmentFound();

        treatmentService.delete(TREATMENT_ID, USER_ID);

        verify(doseRepository).deleteByTreatmentIdAndStatusAfter(TREATMENT_ID, DoseStatus.PENDING, NOW);
        assertEquals(TreatmentStatus.INACTIVE, treatment.getStatus());
        verify(treatmentRepository).save(treatment);
    }

    @Test
    @DisplayName("Excluir tratamento encerrado não mexe nas doses")
    void shouldDeleteCompletedTreatmentWithoutTouchingDoses() {
        treatment.setStatus(TreatmentStatus.COMPLETED);
        givenTreatmentFound();

        treatmentService.delete(TREATMENT_ID, USER_ID);

        verifyNoInteractions(doseRepository);
        assertEquals(TreatmentStatus.INACTIVE, treatment.getStatus());
    }

    @Test
    @DisplayName("Encerrar apaga as doses pendentes futuras e marca COMPLETED")
    void shouldCompleteTreatment() {
        givenTreatmentFound();

        treatmentService.complete(TREATMENT_ID, USER_ID);

        verify(doseRepository).deleteByTreatmentIdAndStatusAfter(TREATMENT_ID, DoseStatus.PENDING, NOW);
        assertEquals(TreatmentStatus.COMPLETED, treatment.getStatus());
    }

    @Test
    @DisplayName("Encerrar tratamento já encerrado é recusado")
    void shouldRejectCompletingTwice() {
        treatment.setStatus(TreatmentStatus.COMPLETED);
        givenTreatmentFound();

        assertThrows(BusinessRuleException.class, () -> treatmentService.complete(TREATMENT_ID, USER_ID));

        verifyNoInteractions(doseRepository);
    }

    @Test
    @DisplayName("Ao tomar a última dose pendente de agora em diante, o tratamento é encerrado")
    void shouldAutoCompleteWhenNoUpcomingDoses() {
        when(doseRepository.countByTreatmentIdAndStatusAndScheduledAtGreaterThanEqual(TREATMENT_ID, DoseStatus.PENDING, NOW)).thenReturn(0L);

        treatmentService.completeIfNoUpcomingDoses(treatment);

        assertEquals(TreatmentStatus.COMPLETED, treatment.getStatus());
        verify(treatmentRepository).save(treatment);
    }

    @Test
    @DisplayName("Com dose pendente pela frente, o tratamento continua ativo")
    void shouldNotAutoCompleteWithUpcomingDoses() {
        when(doseRepository.countByTreatmentIdAndStatusAndScheduledAtGreaterThanEqual(eq(TREATMENT_ID), eq(DoseStatus.PENDING), any())).thenReturn(2L);

        treatmentService.completeIfNoUpcomingDoses(treatment);

        assertEquals(TreatmentStatus.ACTIVE, treatment.getStatus());
        verify(treatmentRepository, never()).save(any());
    }
}
