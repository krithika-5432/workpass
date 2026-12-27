package org.drda.passport.audit;

import org.drda.passport.user.AppUser;
import org.drda.passport.user.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the audit log. MANDATORY means it joins the change being made, so the
 * change and its audit entry are saved together or not at all.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AuditService {

    private final AuditLogRepository logs;
    private final UserRepository users;

    public AuditService(AuditLogRepository logs, UserRepository users) {
        this.logs = logs;
        this.users = users;
    }

    public void record(String action, String recordType, Long recordId, String oldValue, String newValue) {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        Long userId = who != null && who.getPrincipal() instanceof AppUser me ? me.id() : null;
        save(userId, action, recordType, recordId, oldValue, newValue);
    }

    public void recordBySystem(String action, String recordType, Long recordId, String oldValue,
                               String newValue) {
        save(null, action, recordType, recordId, oldValue, newValue);
    }

    private void save(Long userId, String action, String recordType, Long recordId, String oldValue,
                      String newValue) {
        AuditLog entry = new AuditLog();
        entry.setUser(userId == null ? null : users.getReferenceById(userId));
        entry.setAction(action);
        entry.setRecordType(recordType);
        entry.setRecordId(recordId);
        entry.setOldValue(oldValue);
        entry.setNewValue(newValue);
        logs.save(entry);
    }
}
