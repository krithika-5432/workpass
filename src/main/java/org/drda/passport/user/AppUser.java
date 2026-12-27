package org.drda.passport.user;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.drda.passport.common.IndiaTime;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The signed-in user, as Spring Security keeps it in the session. */
public record AppUser(Long id, String name, String email, String passwordHash, Role role,
                      Long contractorId, boolean active, LocalDateTime lockedUntil) implements UserDetails {

    public static AppUser of(User user) {
        Long contractorId = user.getContractor() == null ? null : user.getContractor().getId();
        return new AppUser(user.getId(), user.getName(), user.getEmail(), user.getPasswordHash(),
                user.getRole(), contractorId, user.isActive(), user.getLockedUntil());
    }

    public boolean is(Role wanted) {
        return role == wanted;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public boolean isAccountNonLocked() {
        return lockedUntil == null || !lockedUntil.isAfter(IndiaTime.now());
    }

    // The default text of a record lists every field. This keeps the hash out of logs.
    @Override
    public String toString() {
        return "AppUser[" + id + ", " + role + "]";
    }
}
