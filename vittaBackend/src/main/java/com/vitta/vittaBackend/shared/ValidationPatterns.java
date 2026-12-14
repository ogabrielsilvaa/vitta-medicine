package com.vitta.vittaBackend.shared;

/** Expressões usadas em {@code @Pattern} por DTOs de mais de uma entidade. */
public final class ValidationPatterns {

    /** Pelo menos um caractere que não é espaço: na atualização parcial, o campo pode faltar, mas não vir em branco. */
    public static final String NOT_BLANK = ".*\\S.*";

    private ValidationPatterns() {
    }
}
