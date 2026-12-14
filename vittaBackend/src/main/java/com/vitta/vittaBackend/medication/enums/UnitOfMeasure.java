package com.vitta.vittaBackend.medication.enums;

/**
 * Unidade em que a dose é contada ("tome 1 comprimido", "20 gotas"). A concentração (ex.: 50 mg)
 * fica no nome do medicamento.
 */
public enum UnitOfMeasure {
    MG,
    G,
    ML,
    DROPS,
    TABLETS,
    CAPSULES,
    /** Unidades internacionais (UI), ex.: insulina. */
    UNITS,
    /** Jatos de bombinha/spray. */
    PUFFS
}
