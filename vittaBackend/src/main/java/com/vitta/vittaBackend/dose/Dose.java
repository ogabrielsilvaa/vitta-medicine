package com.vitta.vittaBackend.dose;

import com.vitta.vittaBackend.dose.enums.DoseStatus;
import com.vitta.vittaBackend.doselog.DoseLog;
import com.vitta.vittaBackend.treatment.Treatment;
import com.vitta.vittaBackend.user.User;
import jakarta.persistence.*;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Uma dose de um tratamento num horário. É sempre gerada pelo tratamento (D43) e só muda ao ser tomada;
 * a visibilidade segue o status do tratamento.
 */
@Entity
@Table(name = "doses")
public class Dose {

    /** Pendente há mais que isso depois do horário: aparece como {@code MISSED} (nunca gravado — D44). */
    public static final Duration MISSED_AFTER = Duration.ofHours(2);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DoseStatus status = DoseStatus.PENDING;

    @OneToOne(mappedBy = "dose", cascade = CascadeType.ALL)
    private DoseLog doseLog;

    @ManyToOne(optional = false)
    @JoinColumn(name = "treatment_id", nullable = false)
    private Treatment treatment;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public LocalDateTime getScheduledAt() {
        return scheduledAt;
    }

    public void setScheduledAt(LocalDateTime scheduledAt) {
        this.scheduledAt = scheduledAt;
    }

    public DoseStatus getStatus() {
        return status;
    }

    public void setStatus(DoseStatus status) {
        this.status = status;
    }

    public DoseLog getDoseLog() {
        return doseLog;
    }

    public void setDoseLog(DoseLog doseLog) {
        this.doseLog = doseLog;
    }

    public Treatment getTreatment() {
        return treatment;
    }

    public void setTreatment(Treatment treatment) {
        this.treatment = treatment;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    /** Status mostrado ao usuário: {@code MISSED} quando está pendente e o horário passou há mais de 2 horas. */
    public DoseStatus displayStatus(LocalDateTime now) {
        if (status == DoseStatus.PENDING && scheduledAt.plus(MISSED_AFTER).isBefore(now)) {
            return DoseStatus.MISSED;
        }
        return status;
    }
}
