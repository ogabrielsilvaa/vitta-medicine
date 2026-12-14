package com.vitta.vittaBackend.report.support;

import com.vitta.vittaBackend.medication.enums.UnitOfMeasure;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Textos do relatório em português do Brasil. */
final class ReportFormat {

    static final Locale PT_BR = Locale.of("pt", "BR");

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE", PT_BR);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private ReportFormat() {
    }

    /** "1 comprimido", "1,5 comprimido", "2 comprimidos", "20 gotas", "10 UI". */
    static String dose(BigDecimal amount, UnitOfMeasure unit) {
        boolean plural = amount.compareTo(TWO) >= 0;
        return number(amount) + " " + unit(unit, plural);
    }

    static String number(BigDecimal amount) {
        DecimalFormat format = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(PT_BR));
        return format.format(amount);
    }

    static String date(LocalDate date) {
        return date.format(DATE);
    }

    static String time(LocalDateTime dateTime) {
        return dateTime.format(TIME);
    }

    /** "Segunda-feira, 01/12/2026". */
    static String dayTitle(LocalDate date) {
        String weekday = date.format(WEEKDAY);
        return Character.toUpperCase(weekday.charAt(0)) + weekday.substring(1) + ", " + date(date);
    }

    /** Hora da tomada; com a data quando foi tomada em outro dia. */
    static String takenAt(LocalDateTime takenAt, LocalDate scheduledDate) {
        if (takenAt.toLocalDate().equals(scheduledDate)) {
            return "Tomada às " + time(takenAt);
        }
        return "Tomada em " + takenAt.format(SHORT_DATE) + " às " + time(takenAt);
    }

    private static String unit(UnitOfMeasure unit, boolean plural) {
        return switch (unit) {
            case MG -> "mg";
            case G -> "g";
            case ML -> "mL";
            case UNITS -> "UI";
            case DROPS -> plural ? "gotas" : "gota";
            case TABLETS -> plural ? "comprimidos" : "comprimido";
            case CAPSULES -> plural ? "cápsulas" : "cápsula";
            case PUFFS -> plural ? "jatos" : "jato";
        };
    }
}
