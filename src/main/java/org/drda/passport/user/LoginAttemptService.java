package org.drda.passport.user;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.IndiaTime;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Locks an account for a short time after repeated wrong passwords. */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final int LOCK_MINUTES = 15;

    private final UserRepository users;
    private final AuditService audit;

    public LoginAttemptService(UserRepository users, AuditService audit) {
        this.users = users;
        this.audit = audit;
    }

    @EventListener
    @Transactional
    public void onWrongPassword(AuthenticationFailureBadCredentialsEvent event) {
        users.findByEmailIgnoreCase(event.getAuthentication().getName().trim()).ifPresent(user -> {
            user.setFailedAttempts(user.getFailedAttempts() + 1);
            if (user.getFailedAttempts() >= MAX_FAILURES) {
                user.setFailedAttempts(0);
                user.setLockedUntil(IndiaTime.now().plusMinutes(LOCK_MINUTES));
                audit.recordBySystem("Locked account after wrong passwords", "User", user.getId(), null, null);
            }
        });
    }

    @EventListener
    @Transactional
    public void onSignIn(AuthenticationSuccessEvent event) {
        if (event.getAuthentication().getPrincipal() instanceof AppUser me) {
            users.findById(me.id()).ifPresent(user -> {
                user.setFailedAttempts(0);
                user.setLockedUntil(null);
            });
        }
    }
}
