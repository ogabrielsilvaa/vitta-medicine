package com.vitta.vittaBackend.report.support;

import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReportFormatTest {

    @Test
    @DisplayName("Dose com vírgula e unidade no singular até 1,99 e no plural a partir de 2")
    void shouldFormatDoseWithUnit() {
        assertEquals("1 comprimido", ReportFormat.dose(new BigDecimal("1.00"), UnitOfMeasure.TABLETS));
        assertEquals("1,5 comprimido", ReportFormat.dose(new BigDecimal("1.50"), UnitOfMeasure.TABLETS));
        assertEquals("2 comprimidos", ReportFormat.dose(new BigDecimal("2"), UnitOfMeasure.TABLETS));
        assertEquals("20 gotas", ReportFormat.dose(new BigDecimal("20"), UnitOfMeasure.DROPS));
        assertEquals("1 cápsula", ReportFormat.dose(BigDecimal.ONE, UnitOfMeasure.CAPSULES));
        assertEquals("2 jatos", ReportFormat.dose(new BigDecimal("2"), UnitOfMeasure.PUFFS));
        assertEquals("10 UI", ReportFormat.dose(BigDecimal.TEN, UnitOfMeasure.UNITS));
        assertEquals("2,5 mL", ReportFormat.dose(new BigDecimal("2.5"), UnitOfMeasure.ML));
        assertEquals("1.000 mg", ReportFormat.dose(new BigDecimal("1000"), UnitOfMeasure.MG));
    }

    @Test
    @DisplayName("Título do dia com o dia da semana em maiúscula")
    void shouldFormatDayTitle() {
        assertEquals("Terça-feira, 15/12/2026", ReportFormat.dayTitle(LocalDate.of(2026, 12, 15)));
    }

    @Test
    @DisplayName("Hora da tomada traz a data só quando foi em outro dia")
    void shouldFormatTakenAt() {
        LocalDate scheduled = LocalDate.of(2026, 12, 15);
        assertEquals("Tomada às 08:05", ReportFormat.takenAt(LocalDateTime.of(2026, 12, 15, 8, 5), scheduled));
        assertEquals("Tomada em 16/12 às 01:10", ReportFormat.takenAt(LocalDateTime.of(2026, 12, 16, 1, 10), scheduled));
    }
}
