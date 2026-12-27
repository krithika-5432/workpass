package org.drda.passport.work;

import org.drda.passport.audit.AuditService;
import org.drda.passport.block.BlockRepository;
import org.drda.passport.common.IndianFormat;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.notification.NotificationService;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.Role;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WorkService {

    private final WorkRepository works;
    private final ProgressRepository progress;
    private final ContractorRepository contractors;
    private final BlockRepository blocks;
    private final UserRepository users;
    private final AccessPolicy access;
    private final AuditService audit;
    private final NotificationService notifications;

    public WorkService(WorkRepository works, ProgressRepository progress, ContractorRepository contractors,
                       BlockRepository blocks, UserRepository users, AccessPolicy access,
                       AuditService audit, NotificationService notifications) {
        this.works = works;
        this.progress = progress;
        this.contractors = contractors;
        this.blocks = blocks;
        this.users = users;
        this.access = access;
        this.audit = audit;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public Page<Work> search(AppUser me, WorkFilter filter, Pageable page) {
        Long engineerId = me.is(Role.FIELD_ENGINEER) ? me.id() : null;
        Long officerId = me.is(Role.REVIEWING_OFFICER) ? me.id() : null;
        Long contractorId = me.is(Role.CONTRACTOR) ? me.contractorId() : filter.contractorId();
        return works.search(engineerId, officerId, contractorId, filter.q(), filter.blockId(), filter.status(),
                filter.onlyActive(), filter.dueFrom(), filter.dueTo(), page);
    }

    public Work create(WorkForm form) {
        Work work = new Work();
        copyAgreement(form, work);
        copyAssignment(form, work);
        works.save(work);
        audit.record("Added work", "Work", work.getId(), null, describe(work));
        String link = "/works/" + work.getId();
        notifications.tell(work.getEngineer(), "You were assigned a new work: " + work.getTitle() + ".", link);
        notifications.tellContractor(work.getContractor(), "A new work was recorded: " + work.getTitle() + ".", link);
        return work;
    }

    public void update(Long id, WorkForm form) {
        Work work = works.findById(id).orElseThrow(NotFoundException::new);
        String before = describe(work);
        Long oldEngineer = work.getEngineer().getId();
        copyAssignment(form, work);
        // Once work has started, the agreement is part of the score and cannot change.
        if (work.getStatus() == WorkStatus.AWARDED) {
            copyAgreement(form, work);
        }
        audit.record("Changed work", "Work", id, before, describe(work));
        if (!oldEngineer.equals(work.getEngineer().getId())) {
            notifications.tell(work.getEngineer(), "You were assigned a work: " + work.getTitle() + ".",
                    "/works/" + id);
        }
    }

    public void updateProgress(AppUser me, Long workId, int percent, String note) {
        Work work = access.workOfEngineer(me, workId);
        if (work.isFinished()) {
            throw new RuleException("This work is finished, so its progress cannot change.");
        }
        if (percent < 0 || percent > 100) {
            throw new RuleException("Enter progress from 0 to 100.");
        }
        if (note.isBlank() || note.length() > 500) {
            throw new RuleException("Enter a note of up to 500 characters.");
        }
        ProgressUpdate update = new ProgressUpdate();
        update.setWork(work);
        update.setPercent(percent);
        update.setNote(note.trim());
        update.setCreatedBy(users.getReferenceById(me.id()));
        progress.save(update);

        audit.record("Updated progress", "Work", workId, work.getProgressPercent() + "%", percent + "%");
        work.setProgressPercent(percent);
        if (work.getStatus() == WorkStatus.AWARDED) {
            work.setStatus(WorkStatus.IN_PROGRESS);
        }
    }

    private void copyAssignment(WorkForm form, Work work) {
        User engineer = users.findById(form.engineerId())
                .filter(user -> user.getRole() == Role.FIELD_ENGINEER && user.isActive())
                .orElseThrow(() -> new RuleException("Choose an active field engineer."));
        work.setTitle(form.title().trim());
        work.setEngineer(engineer);
    }

    private void copyAgreement(WorkForm form, Work work) {
        if (!form.dueDate().isAfter(form.startDate())) {
            throw new RuleException("The due date must be after the start date.");
        }
        work.setContractor(contractors.findById(form.contractorId()).orElseThrow(NotFoundException::new));
        work.setBlock(blocks.findById(form.blockId()).orElseThrow(NotFoundException::new));
        work.setContractValue(form.contractValue());
        work.setStartDate(form.startDate());
        work.setOriginalDueDate(form.dueDate());
        work.setCurrentDueDate(form.dueDate());
    }

    private static String describe(Work work) {
        return work.getTitle() + ", " + work.getContractor().getName() + ", " + work.getBlock().getName()
                + ", " + work.getEngineer().getName() + ", " + IndianFormat.rupees(work.getContractValue())
                + ", " + work.getStartDate() + " to " + work.getOriginalDueDate();
    }
}
