package org.drda.passport.user;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tells Spring Security how to find a user when somebody signs in. */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AppUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public AppUser loadUserByUsername(String email) {
        return users.findByEmailIgnoreCase(email.trim())
                .map(AppUser::of)
                .orElseThrow(() -> new UsernameNotFoundException("No such user"));
    }
}
