package com.vitta.vittaBackend.doselog;

import com.vitta.vittaBackend.dose.Dose;
import com.vitta.vittaBackend.user.User;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Registro de uma dose tomada. Só nasce no take da dose, um por dose; a visibilidade segue o status do tratamento.
 */
@Entity
@Table(name = "dose_logs")
public class DoseLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "taken_at", nullable = false)
    private LocalDateTime takenAt;

    @Column(name = "taken_dose", nullable = false, precision = 7, scale = 2)
    private BigDecimal takenDose;

    @Column(length = 255)
    private String notes;

    @OneToOne(optional = false)
    @JoinColumn(name = "dose_id", nullable = false, unique = true)
    private Dose dose;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public LocalDateTime getTakenAt() {
        return takenAt;
    }

    public void setTakenAt(LocalDateTime takenAt) {
        this.takenAt = takenAt;
    }

    public BigDecimal getTakenDose() {
        return takenDose;
    }

    public void setTakenDose(BigDecimal takenDose) {
        this.takenDose = takenDose;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Dose getDose() {
        return dose;
    }

    public void setDose(Dose dose) {
        this.dose = dose;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
