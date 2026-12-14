package com.vitta.vittaBackend.dose.enums;

/**
 * Situação da dose. No banco só existem {@code PENDING} e {@code TAKEN}; {@code MISSED} é calculado na
 * resposta para a dose pendente cujo horário passou há mais de 2 horas, e nunca é gravado (D44).
 */
public enum DoseStatus {
    PENDING,
    TAKEN,
    MISSED
}
