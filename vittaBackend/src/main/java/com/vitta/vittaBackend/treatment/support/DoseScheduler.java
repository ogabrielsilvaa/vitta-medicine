package com.vitta.vittaBackend.treatment.support;

import com.vitta.vittaBackend.treatment.Treatment;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Calcula os horários das doses de um tratamento, do momento atual (ou do início, se for futuro)
 * até o fim do dia de término. Nunca devolve horários no passado.
 */
@Component
public class DoseScheduler {

    public static final LocalTime DEFAULT_FIRST_DOSE_TIME = LocalTime.of(8, 0);

    private final Clock clock;

    public DoseScheduler(Clock clock) {
        this.clock = clock;
    }

    public List<LocalDateTime> schedule(Treatment treatment) {
        LocalDateTime from = LocalDateTime.now(clock);
        LocalDateTime endExclusive = treatment.getEndDate().plusDays(1).atStartOfDay();

        return switch (treatment.getFrequencyType()) {
            case INTERVAL -> byInterval(treatment, from, endExclusive);
            case FIXED_TIMES -> byFixedTimes(treatment, from, endExclusive);
        };
    }

    /** Conta os intervalos a partir da primeira dose do dia de início, para manter os horários ao gerar de novo. */
    private List<LocalDateTime> byInterval(Treatment treatment, LocalDateTime from, LocalDateTime endExclusive) {
        long step = treatment.getIntervalHours();
        LocalTime firstDose = treatment.getFirstDoseTime() != null ? treatment.getFirstDoseTime() : DEFAULT_FIRST_DOSE_TIME;
        LocalDateTime next = treatment.getStartDate().atTime(firstDose);

        if (next.isBefore(from)) {
            long elapsedHours = Duration.between(next, from).toHours();
            next = next.plusHours(elapsedHours / step * step);
            while (next.isBefore(from)) {
                next = next.plusHours(step);
            }
        }

        List<LocalDateTime> doses = new ArrayList<>();
        while (next.isBefore(endExclusive)) {
            doses.add(next);
            next = next.plusHours(step);
        }
        return doses;
    }

    private List<LocalDateTime> byFixedTimes(Treatment treatment, LocalDateTime from, LocalDateTime endExclusive) {
        LocalDate day = treatment.getStartDate().isAfter(from.toLocalDate()) ? treatment.getStartDate() : from.toLocalDate();

        List<LocalDateTime> doses = new ArrayList<>();
        for (; day.atStartOfDay().isBefore(endExclusive); day = day.plusDays(1)) {
            for (LocalTime time : treatment.getTimes()) {
                LocalDateTime dose = day.atTime(time);
                if (!dose.isBefore(from)) {
                    doses.add(dose);
                }
            }
        }
        return doses;
    }
}
