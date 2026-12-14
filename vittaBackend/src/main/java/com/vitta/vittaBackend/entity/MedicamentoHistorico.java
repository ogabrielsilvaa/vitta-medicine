package com.vitta.vittaBackend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.vitta.vittaBackend.enums.GeneralStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "uso_de_medicamento_historico")
public class MedicamentoHistorico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "uso_de_medicamento_historico_id")
    private Integer id;

    @Column(name = "uso_de_medicamento_historico_data_hora_do_uso")
    private LocalDateTime horaDoUso;

    @Column(name = "uso_de_medicamento_historico_dose_tomada")
    private BigDecimal doseTomada;

    @Column(name = "uso_de_medicamento_historico_observacao")
    private String observacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "uso_de_medicamento_historico_status", nullable = false, length = 20)
    private GeneralStatus historicoStatus = GeneralStatus.ACTIVE;

    @OneToOne
    @JoinColumn(name = "dose_id")
    @JsonIgnore
    private Dose dose;

    /**
     * O usuário ao qual este histórico pertence.
     * Relacionamento Muitos-para-Um com a entidade User.
     */
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public LocalDateTime getHoraDoUso() {
        return horaDoUso;
    }

    public void setHoraDoUso(LocalDateTime horaDoUso) {
        this.horaDoUso = horaDoUso;
    }

    public BigDecimal getDoseTomada() {
        return doseTomada;
    }

    public void setDoseTomada(BigDecimal doseTomada) {
        this.doseTomada = doseTomada;
    }

    public String getObservacao() {
        return observacao;
    }

    public void setObservacao(String observacao) {
        this.observacao = observacao;
    }

    public GeneralStatus getHistoricoStatus() {
        return historicoStatus;
    }

    public void setHistoricoStatus(GeneralStatus historicoStatus) {
        this.historicoStatus = historicoStatus;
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
