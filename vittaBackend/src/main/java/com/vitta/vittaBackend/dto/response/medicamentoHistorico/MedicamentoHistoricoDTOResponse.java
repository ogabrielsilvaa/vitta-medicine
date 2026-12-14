package com.vitta.vittaBackend.dto.response.medicamentoHistorico;

import com.vitta.vittaBackend.dto.response.dose.DoseSummaryDTOResponse;
import com.vitta.vittaBackend.dto.response.medication.MedicationSummaryDTOResponse;
import com.vitta.vittaBackend.dto.response.treatment.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.entity.Medication;
import com.vitta.vittaBackend.entity.MedicamentoHistorico;
import com.vitta.vittaBackend.enums.GeneralStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.function.Function;

public class MedicamentoHistoricoDTOResponse {
    private Integer id;
    private LocalDateTime horaDoUso;
    private BigDecimal doseTomada;
    private String observacao;
    private GeneralStatus historicoStatus;
    private TreatmentSummaryDTOResponse treatment;
    private DoseSummaryDTOResponse dose;
    private MedicationSummaryDTOResponse medication;

    private String nomeTratamento;
    private String nomeMedicamento;

    public MedicamentoHistoricoDTOResponse() {
    }

    public MedicamentoHistoricoDTOResponse(MedicamentoHistorico historicoEntity, Function<Medication, MedicationSummaryDTOResponse> toMedicationSummary) {
        this.id = historicoEntity.getId();
        this.horaDoUso = historicoEntity.getHoraDoUso();
        this.doseTomada = historicoEntity.getDoseTomada();
        this.observacao = historicoEntity.getObservacao();
        this.historicoStatus = historicoEntity.getHistoricoStatus();

        if (historicoEntity.getDose() != null) {
            this.dose = DoseSummaryDTOResponse.of(historicoEntity.getDose());

            if (historicoEntity.getDose().getTreatment() != null) {
                this.treatment = TreatmentSummaryDTOResponse.of(historicoEntity.getDose().getTreatment(), toMedicationSummary.apply(historicoEntity.getDose().getTreatment().getMedication()));

                if (historicoEntity.getDose().getTreatment().getMedication() != null) {
                    this.medication = toMedicationSummary.apply(historicoEntity.getDose().getTreatment().getMedication());
                }
            }
        }

        if (historicoEntity.getDose() != null && historicoEntity.getDose().getTreatment() != null) {
            this.nomeTratamento = historicoEntity.getDose().getTreatment().getName();

            if (historicoEntity.getDose().getTreatment().getMedication() != null) {
                this.nomeMedicamento = historicoEntity.getDose().getTreatment().getMedication().getName();
            } else {
                this.nomeMedicamento = "Medicamento Excluído";
            }
        } else {
            this.nomeTratamento = "Tratamento Excluído";
            this.nomeMedicamento = "-";
        }
    }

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

    public TreatmentSummaryDTOResponse getTreatment() {
        return treatment;
    }

    public void setTreatment(TreatmentSummaryDTOResponse treatment) {
        this.treatment = treatment;
    }

    public DoseSummaryDTOResponse getDose() {
        return dose;
    }

    public void setDose(DoseSummaryDTOResponse dose) {
        this.dose = dose;
    }

    public MedicationSummaryDTOResponse getMedication() {
        return medication;
    }

    public void setMedication(MedicationSummaryDTOResponse medication) {
        this.medication = medication;
    }

    public String getNomeTratamento() {
        return nomeTratamento;
    }

    public void setNomeTratamento(String nomeTratamento) {
        this.nomeTratamento = nomeTratamento;
    }

    public String getNomeMedicamento() {
        return nomeMedicamento;
    }

    public void setNomeMedicamento(String nomeMedicamento) {
        this.nomeMedicamento = nomeMedicamento;
    }
}
