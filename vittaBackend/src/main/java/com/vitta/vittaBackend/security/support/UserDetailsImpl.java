package com.vitta.vittaBackend.security.support;

import com.vitta.vittaBackend.user.User;
import com.vitta.vittaBackend.user.enums.UserStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Adapta {@link User} ao Spring Security; só conta {@code ACTIVE} fica habilitada.
 * Nas requisições autenticadas por token, {@code sessionId} é a sessão do access token (nulo no login).
 */
public class UserDetailsImpl implements UserDetails {

    private final User user;
    private final UUID sessionId;

    public UserDetailsImpl(User user) {
        this(user, null);
    }

    public UserDetailsImpl(User user, UUID sessionId) {
        this.user = user;
        this.sessionId = sessionId;
    }

    public User getUser() {
        return user;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return user.getRoles()
                .stream()
                .map(role -> new SimpleGrantedAuthority(role.getName().name()))
                .collect(Collectors.toList());
    }

    public Integer getUserId() {
        return user.getId();
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getEmail();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.getStatus() == UserStatus.ACTIVE;
    }
}
