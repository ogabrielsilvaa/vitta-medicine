package com.vitta.vittaBackend.user.enums;

/**
 * {@code INACTIVE} é conta excluída (soft delete): não entra no sistema e é reativada por um novo cadastro
 * com o mesmo e-mail.
 */
public enum UserStatus {
    ACTIVE,
    INACTIVE
}
