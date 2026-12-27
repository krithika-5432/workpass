package org.drda.passport.scoring;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ScoringVersionService {

    private final ScoringVersionRepository versions;
    private final UserRepository users;
    private final AuditService audit;

    public ScoringVersionService(ScoringVersionRepository versions, UserRepository users, AuditService audit) {
        this.versions = versions;
        this.users = users;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public ScoringVersion get(Long id) {
        return versions.findById(id).orElseThrow(NotFoundException::new);
    }

    /** Starts from the current rules. Only one draft can exist at a time. */
    public ScoringVersion createDraft(AppUser me) {
        return versions.findFirstByStatus(VersionStatus.DRAFT).orElseGet(() -> {
            ScoringVersion current = versions.findFirstByStatus(VersionStatus.PUBLISHED).orElseThrow();
            ScoringVersion draft = new ScoringVersion();
            draft.setVersionNumber(versions.findFirstByOrderByVersionNumberDesc().orElseThrow()
                    .getVersionNumber() + 1);
            draft.setRules(current.getRules());
            draft.setCreatedBy(users.getReferenceById(me.id()));
            versions.save(draft);
            audit.record("Created scoring version", "Scoring rules", draft.getId(), null,
                    "Version " + draft.getVersionNumber());
            return draft;
        });
    }

    public void update(Long id, ScoringRules rules) {
        ScoringVersion draft = draft(id);
        audit.record("Changed scoring draft", "Scoring rules", id, draft.getRules().toString(), rules.toString());
        draft.setRules(rules);
    }

    /** The old version is kept, because saved scores point to it. */
    public void publish(Long id) {
        ScoringVersion draft = draft(id);
        ScoringVersion old = versions.findFirstByStatus(VersionStatus.PUBLISHED).orElseThrow();
        old.setStatus(VersionStatus.RETIRED);
        draft.setStatus(VersionStatus.PUBLISHED);
        draft.setPublishedAt(IndiaTime.now());
        audit.record("Published scoring version", "Scoring rules", id, "Version " + old.getVersionNumber(),
                "Version " + draft.getVersionNumber());
    }

    private ScoringVersion draft(Long id) {
        ScoringVersion version = get(id);
        if (version.getStatus() != VersionStatus.DRAFT) {
            throw new RuleException("A published version cannot be changed. Create a new version.");
        }
        return version;
    }
}
