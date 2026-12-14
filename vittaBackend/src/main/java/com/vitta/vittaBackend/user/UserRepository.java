package com.vitta.vittaBackend.user;

import com.vitta.vittaBackend.user.enums.UserStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByIdAndStatus(Integer id, UserStatus status);

    /** Busca por e-mail já normalizado, incluindo contas {@code INACTIVE} (usado na reativação do cadastro). */
    Optional<User> findByEmail(String email);
}
