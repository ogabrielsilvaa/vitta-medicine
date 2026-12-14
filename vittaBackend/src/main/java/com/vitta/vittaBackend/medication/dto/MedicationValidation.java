package com.vitta.vittaBackend.medication.dto;

/** Regras e mensagens de validação compartilhadas pelos DTOs de medicamento. */
final class MedicationValidation {

    static final int TEXT_MAX = 100;
    static final String NAME_REQUIRED = "O nome do medicamento é obrigatório.";
    static final String NAME_BLANK = "O nome do medicamento não pode ficar em branco.";
    static final String NAME_SIZE = "O nome pode ter no máximo 100 letras.";
    static final String ACTIVE_INGREDIENT_SIZE = "O princípio ativo pode ter no máximo 100 letras.";
    static final String MANUFACTURER_SIZE = "O laboratório pode ter no máximo 100 letras.";
    static final String UNIT_REQUIRED = "Escolha a unidade de medida.";

    private MedicationValidation() {
    }
}
