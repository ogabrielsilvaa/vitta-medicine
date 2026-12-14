package com.vitta.vittaBackend.service.report;

import com.vitta.vittaBackend.enums.medication.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Dados do relatório de doses já calculados, prontos para desenhar. */
public record DoseReport(
        String patientName,
        LocalDate from,
        LocalDate to,
        LocalDateTime generatedAt,
        Totals totals,
        List<TreatmentSummary> treatments,
        List<Day> days,
        List<ActiveTreatment> activeTreatments
) {

    /** Doses que já deviam ter sido tomadas no período: as tomadas e as esquecidas. */
    public record Totals(int expected, int taken, int late, int missed) {

        public int adherencePercent() {
            return expected == 0 ? 0 : Math.round(taken * 100f / expected);
        }
    }

    public record TreatmentSummary(String label, BigDecimal dosage, UnitOfMeasure unit, Totals totals) {
    }

    public record Day(LocalDate date, List<Entry> entries) {
    }

    /** {@code takenAt} é {@code null} na dose esquecida. */
    public record Entry(LocalTime scheduledTime, String label, BigDecimal dose, UnitOfMeasure unit,
                        LocalDateTime takenAt, boolean late, String notes) {
    }

    public record ActiveTreatment(String label, BigDecimal dosage, UnitOfMeasure unit, String schedule,
                                  LocalDate endDate, String instructions) {
    }
}
