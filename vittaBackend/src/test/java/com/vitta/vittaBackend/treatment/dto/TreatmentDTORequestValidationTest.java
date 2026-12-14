package com.vitta.vittaBackend.treatment.dto;

import com.vitta.vittaBackend.treatment.enums.FrequencyType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class TreatmentDTORequestValidationTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 16);

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static <T> Map<String, String> errors(T request) {
        return validator.validate(request).stream()
                .collect(Collectors.toMap(v -> v.getPropertyPath().toString(), ConstraintViolation::getMessage, (a, b) -> a));
    }

    private static TreatmentDTORequest create(BigDecimal dosage, LocalDate end, FrequencyType type, Integer hours,
                                              LocalTime firstDose, List<LocalTime> times) {
        return new TreatmentDTORequest(1, null, dosage, null, START, end, type, hours, firstDose, times, null);
    }

    @Test
    @DisplayName("Cadastro por intervalo completo é válido")
    void shouldAcceptValidIntervalRequest() {
        assertTrue(errors(create(BigDecimal.ONE, START.plusDays(7), FrequencyType.INTERVAL, 8, LocalTime.of(7, 0), null)).isEmpty());
    }

    @Test
    @DisplayName("Campos obrigatórios ausentes trazem mensagem por campo")
    void shouldRequireMandatoryFields() {
        Map<String, String> errors = errors(new TreatmentDTORequest(null, null, null, null, null, null, null, null, null, null, null));

        assertEquals("Escolha o medicamento.", errors.get("medicationId"));
        assertEquals("Informe a dose.", errors.get("dosage"));
        assertEquals("Informe a data de início.", errors.get("startDate"));
        assertEquals("Informe a data de término.", errors.get("endDate"));
        assertEquals("Escolha a frequência.", errors.get("frequencyType"));
    }

    @Test
    @DisplayName("Intervalo exige as horas, de 1 a 168, e não aceita horários fixos")
    void shouldValidateIntervalFields() {
        assertEquals("Informe de quantas em quantas horas.",
                errors(create(BigDecimal.ONE, START, FrequencyType.INTERVAL, null, null, null)).get("intervalHours"));
        assertEquals("O intervalo deve ser de 1 a 168 horas (7 dias).",
                errors(create(BigDecimal.ONE, START, FrequencyType.INTERVAL, 169, null, null)).get("intervalHours"));
        assertEquals("Os horários só valem para a frequência \"horários fixos\".",
                errors(create(BigDecimal.ONE, START, FrequencyType.INTERVAL, 8, null, List.of(LocalTime.NOON))).get("times"));
    }

    @Test
    @DisplayName("Horários fixos exigem ao menos um horário e não aceitam intervalo nem primeira dose")
    void shouldValidateFixedTimesFields() {
        Map<String, String> errors = errors(create(BigDecimal.ONE, START, FrequencyType.FIXED_TIMES, 8, LocalTime.of(7, 0), List.of()));

        assertEquals("Informe pelo menos um horário.", errors.get("times"));
        assertEquals("O intervalo só vale para a frequência \"a cada X horas\".", errors.get("intervalHours"));
        assertEquals("O horário da primeira dose só vale para a frequência \"a cada X horas\".", errors.get("firstDoseTime"));
    }

    @Test
    @DisplayName("Término antes do início e dose inválida são recusados")
    void shouldRejectEndBeforeStartAndInvalidDosage() {
        Map<String, String> errors = errors(create(new BigDecimal("0.505"), START.minusDays(1), FrequencyType.INTERVAL, 8, null, null));

        assertEquals("A data de término não pode ser antes da data de início.", errors.get("endDate"));
        assertEquals("Informe a dose com no máximo 2 casas depois da vírgula.", errors.get("dosage"));
        assertEquals("A dose deve ser maior que zero.",
                errors(create(BigDecimal.ZERO, START, FrequencyType.INTERVAL, 8, null, null)).get("dosage"));
    }

    @Test
    @DisplayName("Na atualização, sem frequência, não há checagem de coerência; com frequência, vale a mesma regra")
    void shouldValidateUpdateOnlyWhenFrequencyIsSent() {
        TreatmentUpdateDTORequest onlyTimes = new TreatmentUpdateDTORequest(null, null, null, null, null, null, null, null,
                List.of(LocalTime.NOON), null);
        TreatmentUpdateDTORequest newFrequency = new TreatmentUpdateDTORequest(null, null, null, null, null,
                FrequencyType.INTERVAL, null, null, null, null);

        assertTrue(errors(onlyTimes).isEmpty());
        assertEquals("Informe de quantas em quantas horas.", errors(newFrequency).get("intervalHours"));
    }
}
