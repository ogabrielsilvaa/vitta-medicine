package com.vitta.vittaBackend.treatment.dto;

import com.vitta.vittaBackend.treatment.enums.FrequencyType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Campos do cronograma lidos pelo {@link ValidSchedule}. */
interface ScheduleFields {

    LocalDate startDate();

    LocalDate endDate();

    FrequencyType frequencyType();

    Integer intervalHours();

    LocalTime firstDoseTime();

    List<LocalTime> times();
}
