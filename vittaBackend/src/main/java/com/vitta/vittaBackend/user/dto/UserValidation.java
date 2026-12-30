package com.vitta.vittaBackend.user.dto;

/** Regras e mensagens de validação compartilhadas pelos DTOs de usuário. */
final class UserValidation {

    static final int NAME_MAX = 100;
    static final String NAME_SIZE = "O nome pode ter no máximo 100 letras.";
    static final String PHONE_PATTERN = "^\\D*(\\d\\D*){10,11}$";
    static final String PHONE_MESSAGE = "Informe o telefone com DDD, por exemplo (11) 91234-5678.";
    static final String PASSWORD_MESSAGE = "A senha precisa ter pelo menos 8 caracteres.";

    private UserValidation() {
    }
}
