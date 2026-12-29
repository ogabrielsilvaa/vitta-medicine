package com.vitta.vittaBackend;

import com.vitta.vittaBackend.dose.Dose;
import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.doselog.DoseLog;
import com.vitta.vittaBackend.doselog.DoseLogRepository;
import com.vitta.vittaBackend.errorlog.ErrorLogService;
import com.vitta.vittaBackend.exception.GlobalExceptionHandler;
import com.vitta.vittaBackend.medication.Medication;
import com.vitta.vittaBackend.medication.MedicationRepository;
import com.vitta.vittaBackend.medication.enums.MedicationStatus;
import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import com.vitta.vittaBackend.security.RoleRepository;
import com.vitta.vittaBackend.security.enums.RoleName;
import com.vitta.vittaBackend.treatment.Treatment;
import com.vitta.vittaBackend.treatment.enums.AlertType;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Confere no Postgres local (docker compose) as regras criadas pelas migrations, com rollback ao fim. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DatabaseSchemaTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MedicationRepository medicationRepository;

    @Autowired
    private DoseLogRepository doseLogRepository;

    @ParameterizedTest
    @EnumSource(RoleName.class)
    @DisplayName("Toda role do código existe no banco")
    void shouldSeedEveryRole(RoleName roleName) {
        assertTrue(roleRepository.findByName(roleName).isPresent());
    }

    @Test
    @DisplayName("E-mail repetido vira 409")
    void shouldRejectDuplicateEmail() {
        User user = em.persistAndFlush(newUser());
        User duplicate = newUser();
        duplicate.setEmail(user.getEmail());

        assertProblem(409, "Já existe uma conta com este e-mail.", () -> userRepository.saveAndFlush(duplicate));
    }

    @Test
    @DisplayName("Medicamento ativo com o mesmo nome, sem diferenciar maiúsculas, vira 409")
    void shouldRejectDuplicateActiveMedicationName() {
        User user = em.persist(newUser());
        em.persistAndFlush(newMedication(user, "Losartana", MedicationStatus.ACTIVE));

        assertProblem(409, "Você já tem um medicamento com este nome.",
                () -> medicationRepository.saveAndFlush(newMedication(user, "LOSARTANA", MedicationStatus.ACTIVE)));
    }

    @Test
    @DisplayName("O nome pode se repetir em medicamento excluído ou de outro usuário")
    void shouldAllowNameOfInactiveOrOtherUsersMedication() {
        User user = em.persist(newUser());
        User otherUser = em.persist(newUser());
        em.persist(newMedication(user, "Losartana", MedicationStatus.INACTIVE));
        em.persist(newMedication(otherUser, "Losartana", MedicationStatus.ACTIVE));

        assertDoesNotThrow(() -> medicationRepository.saveAndFlush(newMedication(user, "Losartana", MedicationStatus.ACTIVE)));
    }

    @Test
    @DisplayName("Segundo registro da mesma dose vira 422")
    void shouldRejectSecondLogOfSameDose() {
        Dose dose = em.persist(newDose(DoseStatus.TAKEN));
        em.persistAndFlush(newLog(dose));

        assertProblem(422, "Esta dose já foi marcada como tomada.", () -> doseLogRepository.saveAndFlush(newLog(dose)));
    }

    @Test
    @DisplayName("O banco recusa gravar MISSED, que só existe na resposta")
    void shouldRejectMissedStatus() {
        Dose dose = newDose(DoseStatus.MISSED);

        assertThrows(RuntimeException.class, () -> em.persistAndFlush(dose));
    }

    private void assertProblem(int status, String detail, Executable action) {
        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class, action);
        ProblemDetail problem = new GlobalExceptionHandler(mock(ErrorLogService.class))
                .handleDataIntegrityViolation(ex, new MockHttpServletRequest());
        assertEquals(status, problem.getStatus());
        assertEquals(detail, problem.getDetail());
    }

    private User newUser() {
        User user = new User();
        user.setName("Teste");
        user.setPhone("11999999999");
        user.setEmail("schema-" + UUID.randomUUID() + "@teste.com");
        user.setPassword("x".repeat(60));
        return user;
    }

    private Medication newMedication(User user, String name, MedicationStatus status) {
        Medication medication = new Medication();
        medication.setName(name);
        medication.setUnitOfMeasure(UnitOfMeasure.TABLETS);
        medication.setStatus(status);
        medication.setUser(user);
        return medication;
    }

    private Dose newDose(DoseStatus status) {
        User user = em.persist(newUser());
        Treatment treatment = new Treatment();
        treatment.setName("Tratamento");
        treatment.setDosage(BigDecimal.ONE);
        treatment.setStartDate(LocalDate.of(2026, 1, 1));
        treatment.setEndDate(LocalDate.of(2026, 1, 2));
        treatment.setFrequencyType(FrequencyType.FIXED_TIMES);
        treatment.setTimes(List.of(LocalTime.of(8, 0)));
        treatment.setAlertType(AlertType.PUSH_NOTIFICATION);
        treatment.setUser(user);
        treatment.setMedication(em.persist(newMedication(user, "Losartana", MedicationStatus.ACTIVE)));
        em.persist(treatment);

        Dose dose = new Dose();
        dose.setScheduledAt(LocalDateTime.of(2026, 1, 1, 8, 0));
        dose.setStatus(status);
        dose.setTreatment(treatment);
        dose.setUser(user);
        return dose;
    }

    private DoseLog newLog(Dose dose) {
        DoseLog log = new DoseLog();
        log.setDose(dose);
        log.setUser(dose.getUser());
        log.setTakenAt(dose.getScheduledAt());
        log.setTakenDose(BigDecimal.ONE);
        return log;
    }
}
