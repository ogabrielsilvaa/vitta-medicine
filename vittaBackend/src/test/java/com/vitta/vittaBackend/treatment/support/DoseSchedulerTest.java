package com.vitta.vittaBackend.treatment.support;

import com.vitta.vittaBackend.treatment.Treatment;
import com.vitta.vittaBackend.treatment.enums.FrequencyType;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static com.vitta.vittaBackend.shared.TestClock.CLOCK;
import static com.vitta.vittaBackend.shared.TestClock.NOW;
import static org.junit.jupiter.api.Assertions.*;

class DoseSchedulerTest {

    private final DoseScheduler scheduler = new DoseScheduler(CLOCK);

    private static Treatment interval(LocalDate start, LocalDate end, int hours, LocalTime firstDose) {
        Treatment treatment = new Treatment();
        treatment.setStartDate(start);
        treatment.setEndDate(end);
        treatment.setFrequencyType(FrequencyType.INTERVAL);
        treatment.setIntervalHours(hours);
        treatment.setFirstDoseTime(firstDose);
        return treatment;
    }

    private static Treatment fixedTimes(LocalDate start, LocalDate end, LocalTime... times) {
        Treatment treatment = new Treatment();
        treatment.setStartDate(start);
        treatment.setEndDate(end);
        treatment.setFrequencyType(FrequencyType.FIXED_TIMES);
        treatment.setTimes(List.of(times));
        return treatment;
    }

    @Test
    @DisplayName("Intervalo: começa no horário da primeira dose e vai até o fim do dia de término")
    void shouldScheduleByIntervalFromFirstDoseTime() {
        LocalDate day = LocalDate.of(2026, 12, 16);

        List<LocalDateTime> doses = scheduler.schedule(interval(day, day, 8, LocalTime.of(7, 0)));

        assertEquals(List.of(day.atTime(7, 0), day.atTime(15, 0), day.atTime(23, 0)), doses);
    }

    @Test
    @DisplayName("Intervalo sem horário da primeira dose usa 08:00")
    void shouldUseDefaultFirstDoseTime() {
        LocalDate day = LocalDate.of(2026, 12, 16);

        List<LocalDateTime> doses = scheduler.schedule(interval(day, day, 12, null));

        assertEquals(List.of(day.atTime(8, 0), day.atTime(20, 0)), doses);
    }

    @Test
    @DisplayName("Intervalo iniciado no passado: só doses de agora em diante, mantendo os horários do início")
    void shouldKeepIntervalPhaseWhenStartIsInThePast() {
        Treatment treatment = interval(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15), 5, LocalTime.of(8, 0));

        List<LocalDateTime> doses = scheduler.schedule(treatment);

        assertEquals(List.of(LocalDateTime.of(2026, 12, 15, 14, 0), LocalDateTime.of(2026, 12, 15, 19, 0)), doses);
    }

    @Test
    @DisplayName("Intervalo de 168 horas gera uma dose por semana")
    void shouldScheduleWeeklyDoses() {
        Treatment treatment = interval(LocalDate.of(2026, 12, 16), LocalDate.of(2027, 1, 5), 168, null);

        List<LocalDateTime> doses = scheduler.schedule(treatment);

        assertEquals(List.of(
                LocalDateTime.of(2026, 12, 16, 8, 0),
                LocalDateTime.of(2026, 12, 23, 8, 0),
                LocalDateTime.of(2026, 12, 30, 8, 0)), doses);
    }

    @Test
    @DisplayName("Horários fixos: todos os horários de cada dia")
    void shouldScheduleFixedTimesEveryDay() {
        Treatment treatment = fixedTimes(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17), LocalTime.of(8, 0), LocalTime.of(20, 0));

        List<LocalDateTime> doses = scheduler.schedule(treatment);

        assertEquals(List.of(
                LocalDateTime.of(2026, 12, 16, 8, 0),
                LocalDateTime.of(2026, 12, 16, 20, 0),
                LocalDateTime.of(2026, 12, 17, 8, 0),
                LocalDateTime.of(2026, 12, 17, 20, 0)), doses);
    }

    @Test
    @DisplayName("Horários fixos iniciados no passado: pula os dias e horários que já passaram")
    void shouldSkipPastFixedTimes() {
        Treatment treatment = fixedTimes(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15),
                LocalTime.of(8, 0), LocalTime.of(12, 0), LocalTime.of(20, 0));

        List<LocalDateTime> doses = scheduler.schedule(treatment);

        assertEquals(List.of(LocalDateTime.of(2026, 12, 15, 12, 0), LocalDateTime.of(2026, 12, 15, 20, 0)), doses);
    }

    @Test
    @DisplayName("Término no passado não gera doses")
    void shouldReturnEmptyWhenEndDateHasPassed() {
        Treatment treatment = interval(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 14), 8, null);

        assertTrue(scheduler.schedule(treatment).isEmpty());
    }
}
