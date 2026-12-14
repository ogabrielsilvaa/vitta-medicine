package com.vitta.vittaBackend.treatment.support;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

/** Grava uma lista de horários como texto {@code "08:00,20:00"}; lista vazia ou nula vira {@code null}. */
@Converter
public class LocalTimeListConverter implements AttributeConverter<List<LocalTime>, String> {

    @Override
    public String convertToDatabaseColumn(List<LocalTime> times) {
        if (times == null || times.isEmpty()) {
            return null;
        }
        return String.join(",", times.stream().map(LocalTime::toString).toList());
    }

    @Override
    public List<LocalTime> convertToEntityAttribute(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Arrays.stream(value.split(",")).map(LocalTime::parse).toList();
    }
}
