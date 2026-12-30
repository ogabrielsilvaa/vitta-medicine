package com.vitta.vittaBackend.treatment.dto;

/** Regras e mensagens de validação de tratamento; as públicas valem também fora dos DTOs dele (service e tomada da dose). */
public final class TreatmentValidation {

    static final int NAME_MAX = 100;
    static final int INSTRUCTIONS_MAX = 500;
    public static final int DOSAGE_INTEGER_DIGITS = 5;
    public static final int DOSAGE_FRACTION_DIGITS = 2;
    static final int INTERVAL_MIN = 1;
    static final int INTERVAL_MAX = 168;
    static final int TIMES_MAX = 24;
    static final String TIME_PATTERN = "HH:mm";

    static final String MEDICATION_REQUIRED = "Escolha o medicamento.";
    static final String NAME_SIZE = "O nome pode ter no máximo 100 letras.";
    static final String DOSAGE_REQUIRED = "Informe a dose.";
    public static final String DOSAGE_POSITIVE = "A dose deve ser maior que zero.";
    public static final String DOSAGE_DIGITS = "Informe a dose com no máximo 2 casas depois da vírgula.";
    static final String INSTRUCTIONS_SIZE = "As instruções podem ter no máximo 500 letras.";
    static final String START_DATE_REQUIRED = "Informe a data de início.";
    static final String END_DATE_REQUIRED = "Informe a data de término.";
    public static final String END_BEFORE_START = "A data de término não pode ser antes da data de início.";
    static final String FREQUENCY_REQUIRED = "Escolha a frequência.";
    static final String INTERVAL_REQUIRED = "Informe de quantas em quantas horas.";
    static final String INTERVAL_RANGE = "O intervalo deve ser de 1 a 168 horas (7 dias).";
    static final String INTERVAL_NOT_ALLOWED = "O intervalo só vale para a frequência \"a cada X horas\".";
    static final String FIRST_DOSE_NOT_ALLOWED = "O horário da primeira dose só vale para a frequência \"a cada X horas\".";
    public static final String TIMES_REQUIRED = "Informe pelo menos um horário.";
    static final String TIMES_SIZE = "Informe no máximo 24 horários.";
    static final String TIME_EMPTY = "Preencha todos os horários.";
    static final String TIMES_NOT_ALLOWED = "Os horários só valem para a frequência \"horários fixos\".";

    private TreatmentValidation() {
    }
}
