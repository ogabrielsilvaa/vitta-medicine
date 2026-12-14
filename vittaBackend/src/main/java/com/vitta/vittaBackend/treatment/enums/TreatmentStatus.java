package com.vitta.vittaBackend.treatment.enums;

import java.util.List;

/** {@code COMPLETED}: encerrado (manualmente ou ao tomar a última dose). {@code INACTIVE}: excluído (exclusão lógica). */
public enum TreatmentStatus {
    ACTIVE,
    COMPLETED,
    INACTIVE;

    /** Status que o usuário vê: o tratamento, suas doses e seus registros de tomada. Excluído fica de fora (404). */
    public static final List<TreatmentStatus> VISIBLE = List.of(ACTIVE, COMPLETED);
}
