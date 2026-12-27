package org.drda.passport.user;

import java.util.Objects;

import org.drda.passport.audit.AuditService;
import org.drda.passport.block.BlockRepository;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.work.WorkRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

    public static final int MIN_PASSWORD = 10;
    // BCrypt reads only the first 72 bytes, so longer passwords are refused.
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final ContractorRepository contractors;
    private final BlockRepository blocks;
    private final WorkRepository works;
    private final PasswordEncoder passwords;
    private final AuditService audit;

    public UserService(UserRepository users, ContractorRepository contractors, BlockRepository blocks,
                       WorkRepository works, PasswordEncoder passwords, AuditService audit) {
        this.users = users;
        this.contractors = contractors;
        this.blocks = blocks;
        this.works = works;
        this.passwords = passwords;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public User get(Long id) {
        return users.findById(id).orElseThrow(NotFoundException::new);
    }

    public User create(UserForm form) {
        checkPassword(form.temporaryPassword());
        User user = new User();
        copy(form, user);
        user.setPasswordHash(passwords.encode(form.temporaryPassword()));
        user.setMustChangePassword(true);
        users.save(user);
        audit.record("Added user", "User", user.getId(), null, describe(user));
        return user;
    }

    public void update(Long id, UserForm form) {
        User user = get(id);
        if (user.getRole() != form.role() && isResponsibleForWork(user)) {
            throw new RuleException("This person has blocks or works. Assign those to someone else "
                    + "before changing the role.");
        }
        String before = describe(user);
        copy(form, user);
        audit.record("Changed user", "User", id, before, describe(user));
    }

    public void setActive(Long id, boolean active, AppUser me) {
        if (id.equals(me.id())) {
            throw new RuleException("You cannot deactivate your own account.");
        }
        User user = get(id);
        user.setActive(active);
        audit.record(active ? "Activated user" : "Deactivated user", "User", id, null, user.getName());
    }

    /** The user must choose a new password at the next sign-in. */
    public void resetPassword(Long id, String temporaryPassword) {
        checkPassword(temporaryPassword);
        User user = get(id);
        user.setPasswordHash(passwords.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        audit.record("Reset password", "User", id, null, null);
    }

    public void changeOwnPassword(AppUser me, String current, String next, String repeated) {
        User user = get(me.id());
        if (current == null || !passwords.matches(current, user.getPasswordHash())) {
            throw new RuleException("The current password is incorrect.");
        }
        checkPassword(next);
        if (!next.equals(repeated)) {
            throw new RuleException("The two new passwords do not match.");
        }
        if (next.equals(current)) {
            throw new RuleException("Choose a password that is different from the current one.");
        }
        user.setPasswordHash(passwords.encode(next));
        user.setMustChangePassword(false);
        audit.record("Changed own password", "User", user.getId(), null, null);
    }

    private boolean isResponsibleForWork(User user) {
        return blocks.existsByReviewingOfficerId(user.getId()) || works.existsByEngineerId(user.getId());
    }

    private void copy(UserForm form, User user) {
        String email = form.email().trim().toLowerCase();
        users.findByEmailIgnoreCase(email)
                .filter(other -> !Objects.equals(other.getId(), user.getId()))
                .ifPresent(other -> {
                    throw new RuleException("Another user already has this email address.");
                });
        if (form.role() == Role.CONTRACTOR && form.contractorId() == null) {
            throw new RuleException("Choose which contractor this account belongs to.");
        }
        user.setName(form.name().trim());
        user.setEmail(email);
        user.setRole(form.role());
        user.setContractor(form.role() == Role.CONTRACTOR
                ? contractors.findById(form.contractorId()).orElseThrow(NotFoundException::new)
                : null);
    }

    private static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new RuleException("Use a password with at least " + MIN_PASSWORD + " characters.");
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new RuleException("This password is too long.");
        }
    }

    private static String describe(User user) {
        return user.getName() + ", " + user.getEmail() + ", " + user.getRole().label();
    }
}
