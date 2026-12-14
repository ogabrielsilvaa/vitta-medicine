package com.vitta.vittaBackend.dose;

import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.doselog.DoseLog;
import com.vitta.vittaBackend.doselog.DoseLogRepository;
import com.vitta.vittaBackend.medication.Medication;
import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import com.vitta.vittaBackend.treatment.Treatment;
import com.vitta.vittaBackend.treatment.TreatmentRepository;
import com.vitta.vittaBackend.treatment.enums.AlertType;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import com.vitta.vittaBackend.treatment.enums.TreatmentStatus;
import com.vitta.vittaBackend.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Roda as exclusões da retenção no Postgres local (docker compose), com rollback ao fim. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DoseRetentionRepositoryTest {

    private static final LocalDateTime DOSE_CUTOFF = LocalDateTime.of(2025, 12, 14, 10, 0);
    private static final LocalDate TREATMENT_CUTOFF = DOSE_CUTOFF.toLocalDate();

    @Autowired
    private TestEntityManager em;

    @Autowired
    private DoseLogRepository doseLogRepository;

    @Autowired
    private DoseRepository doseRepository;

    @Autowired
    private TreatmentRepository treatmentRepository;

    private User user;
    private User otherUser;
    private Medication medication;

    @BeforeEach
    void setUp() {
        user = persistUser();
        otherUser = persistUser();
        medication = persistMedication(user);
    }

    private void purge(Integer userId) {
        em.flush();
        doseLogRepository.deleteExpiredByUser(userId, DOSE_CUTOFF, TREATMENT_CUTOFF);
        doseRepository.deleteExpiredByUser(userId, DOSE_CUTOFF, TREATMENT_CUTOFF);
        treatmentRepository.deleteExpiredByUser(userId, TREATMENT_CUTOFF);
        em.clear();
    }

    @Test
    @DisplayName("Doses de antes do corte saem com o registro; as do corte em diante e o tratamento dentro do prazo ficam")
    void shouldDeleteOnlyDosesBeforeCutoff() {
        Treatment treatment = persistTreatment(user, medication, TreatmentStatus.COMPLETED, LocalDate.of(2025, 6, 1), TREATMENT_CUTOFF);
        Dose oldTaken = persistDose(treatment, DOSE_CUTOFF.minusMinutes(1), true);
        Dose oldMissed = persistDose(treatment, DOSE_CUTOFF.minusDays(30), false);
        Dose atCutoff = persistDose(treatment, DOSE_CUTOFF, true);
        DoseLog oldLog = oldTaken.getDoseLog();
        DoseLog keptLog = atCutoff.getDoseLog();

        purge(user.getId());

        assertNull(em.find(Dose.class, oldTaken.getId()));
        assertNull(em.find(DoseLog.class, oldLog.getId()));
        assertNull(em.find(Dose.class, oldMissed.getId()));
        assertNotNull(em.find(Dose.class, atCutoff.getId()));
        assertNotNull(em.find(DoseLog.class, keptLog.getId()));
        assertNotNull(em.find(Treatment.class, treatment.getId()));
    }

    @Test
    @DisplayName("Tratamento com término antes do corte sai em qualquer status, com todas as doses, até as depois do término")
    void shouldDeleteExpiredTreatmentsInAnyStatus() {
        Treatment active = persistTreatment(user, medication, TreatmentStatus.ACTIVE, LocalDate.of(2025, 1, 1), TREATMENT_CUTOFF.minusDays(1));
        Treatment completed = persistTreatment(user, medication, TreatmentStatus.COMPLETED, LocalDate.of(2024, 6, 1), LocalDate.of(2024, 12, 1));
        Treatment inactive = persistTreatment(user, medication, TreatmentStatus.INACTIVE, LocalDate.of(2024, 6, 1), LocalDate.of(2024, 12, 1));
        persistDose(active, LocalDateTime.of(2025, 6, 1, 8, 0), true);
        Dose afterEndInsidePeriod = persistDose(active, DOSE_CUTOFF.plusDays(10), true);
        DoseLog afterEndLog = afterEndInsidePeriod.getDoseLog();
        persistDose(completed, LocalDateTime.of(2024, 7, 1, 8, 0), true);

        purge(user.getId());

        assertNull(em.find(Treatment.class, active.getId()));
        assertNull(em.find(Treatment.class, completed.getId()));
        assertNull(em.find(Treatment.class, inactive.getId()));
        assertNull(em.find(Dose.class, afterEndInsidePeriod.getId()));
        assertNull(em.find(DoseLog.class, afterEndLog.getId()));
    }

    @Test
    @DisplayName("Só os dados do próprio usuário são apagados")
    void shouldNotTouchOtherUsers() {
        Medication otherMedication = persistMedication(otherUser);
        Treatment otherTreatment = persistTreatment(otherUser, otherMedication, TreatmentStatus.COMPLETED, LocalDate.of(2024, 6, 1), LocalDate.of(2024, 12, 1));
        Dose otherDose = persistDose(otherTreatment, LocalDateTime.of(2024, 7, 1, 8, 0), true);
        DoseLog otherLog = otherDose.getDoseLog();

        purge(user.getId());

        assertNotNull(em.find(Treatment.class, otherTreatment.getId()));
        assertNotNull(em.find(Dose.class, otherDose.getId()));
        assertNotNull(em.find(DoseLog.class, otherLog.getId()));
        assertNotNull(em.find(Medication.class, otherMedication.getId()));
    }

    @Test
    @DisplayName("Medicamento e usuário ficam mesmo quando todo o resto sai")
    void shouldKeepMedicationAndUser() {
        Treatment treatment = persistTreatment(user, medication, TreatmentStatus.COMPLETED, LocalDate.of(2024, 6, 1), LocalDate.of(2024, 12, 1));
        persistDose(treatment, LocalDateTime.of(2024, 7, 1, 8, 0), true);

        purge(user.getId());

        assertNotNull(em.find(Medication.class, medication.getId()));
        assertNotNull(em.find(User.class, user.getId()));
        assertEquals(List.of(), treatmentRepository.findAllByUserIdAndStatusInOrderByStartDateAscIdAsc(
                user.getId(), List.of(TreatmentStatus.values())));
    }

    private User persistUser() {
        User u = new User();
        u.setName("Teste");
        u.setPhone("11999999999");
        u.setEmail("retencao-" + UUID.randomUUID() + "@teste.com");
        u.setPassword("x".repeat(60));
        return em.persist(u);
    }

    private Medication persistMedication(User owner) {
        Medication m = new Medication();
        m.setName("Losartana 50 mg");
        m.setUnitOfMeasure(UnitOfMeasure.MG);
        m.setUser(owner);
        return em.persist(m);
    }

    private Treatment persistTreatment(User owner, Medication med, TreatmentStatus status, LocalDate start, LocalDate end) {
        Treatment t = new Treatment();
        t.setName("Tratamento");
        t.setDosage(BigDecimal.ONE);
        t.setStartDate(start);
        t.setEndDate(end);
        t.setFrequencyType(FrequencyType.FIXED_TIMES);
        t.setTimes(List.of(LocalTime.of(8, 0)));
        t.setAlertType(AlertType.PUSH_NOTIFICATION);
        t.setStatus(status);
        t.setUser(owner);
        t.setMedication(med);
        return em.persist(t);
    }

    private Dose persistDose(Treatment treatment, LocalDateTime scheduledAt, boolean taken) {
        Dose d = new Dose();
        d.setScheduledAt(scheduledAt);
        d.setTreatment(treatment);
        d.setUser(treatment.getUser());
        d.setStatus(taken ? DoseStatus.TAKEN : DoseStatus.PENDING);
        em.persist(d);
        if (taken) {
            DoseLog log = new DoseLog();
            log.setTakenAt(scheduledAt);
            log.setTakenDose(BigDecimal.ONE);
            log.setDose(d);
            log.setUser(treatment.getUser());
            d.setDoseLog(em.persist(log));
        }
        return d;
    }
}
