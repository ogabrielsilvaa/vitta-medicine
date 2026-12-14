package com.vitta.vittaBackend.shared;

import com.vitta.vittaBackend.exception.BusinessRuleException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Regra do período das listagens por data (doses e histórico): os dois dias inclusos, no máximo 62 dias. */
public final class PeriodValidation {

    public static final int MAX_DAYS = 62;
    public static final String INVERTED = "A data final não pode ser antes da data inicial.";
    public static final String TOO_LONG = "Escolha um período de até 62 dias.";

    private PeriodValidation() {
    }

    /** @throws BusinessRuleException se o período estiver invertido ou passar de 62 dias */
    public static void check(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BusinessRuleException(INVERTED);
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw new BusinessRuleException(TOO_LONG);
        }
    }
}
