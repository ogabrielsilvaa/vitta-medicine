package com.vitta.vittaBackend.user;

import com.vitta.vittaBackend.security.Role;
import com.vitta.vittaBackend.user.enums.UserStatus;
import jakarta.persistence.*;

import java.util.List;

/**
 * Conta do usuário, dona de todos os dados (medicamentos, tratamentos, doses e histórico).
 * A exclusão é lógica: {@code status = INACTIVE}.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String name;

    /** Só dígitos, com DDD. */
    @Column(nullable = false, length = 15)
    private String phone;

    /** Sempre normalizado: sem espaços nas pontas e em minúsculas. */
    @Column(nullable = false, unique = true)
    private String email;

    /** Hash BCrypt, nunca a senha em texto. */
    @Column(nullable = false, length = 60)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    /** {@code public_id} da foto no Cloudinary; a URL é gerada a cada resposta e não é guardada. */
    @Column(name = "photo_public_id")
    private String photoPublicId;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private List<Role> roles;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public UserStatus getStatus() {
        return status;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public String getPhotoPublicId() {
        return photoPublicId;
    }

    public void setPhotoPublicId(String photoPublicId) {
        this.photoPublicId = photoPublicId;
    }

    public List<Role> getRoles() {
        return roles;
    }

    public void setRoles(List<Role> roles) {
        this.roles = roles;
    }
}
