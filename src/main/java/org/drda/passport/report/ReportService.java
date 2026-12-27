package org.drda.passport.report;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.evidence.EvidenceFile;
import org.drda.passport.evidence.EvidenceRepository;
import org.drda.passport.evidence.EvidenceService;
import org.drda.passport.notification.NotificationService;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.AccessPolicy;
import org.drda.passport.work.Work;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;

/** Everything a field engineer does with a report before an officer sees it. */
@Service
@Transactional
public class ReportService {

    private static final Set<ReportType> BEFORE_START =
            Set.of(ReportType.DELAY, ReportType.EXTENSION, ReportType.PENALTY, ReportType.ABANDONMENT);
    // Defects and penalties can still appear after a work is finished.
    private static final Set<ReportType> AFTER_FINISH = Set.of(ReportType.INSPECTION, ReportType.PENALTY);
    private static final Set<ReportType> ENDS_WORK = Set.of(ReportType.COMPLETION, ReportType.ABANDONMENT);

    private final ReportRepository reports;
    private final DefectRepository defects;
    private final EvidenceRepository evidenceFiles;
    private final EvidenceService evidence;
    private final UserRepository users;
    private final AccessPolicy access;
    private final ReportValidator validator;
    private final AuditService audit;
    private final NotificationService notifications;

    public ReportService(ReportRepository reports, DefectRepository defects, EvidenceRepository evidenceFiles,
                         EvidenceService evidence, UserRepository users, AccessPolicy access,
                         ReportValidator validator, AuditService audit, NotificationService notifications) {
        this.reports = reports;
        this.defects = defects;
        this.evidenceFiles = evidenceFiles;
        this.evidence = evidence;
        this.users = users;
        this.access = access;
        this.validator = validator;
        this.audit = audit;
        this.notifications = notifications;
    }

    public boolean isAllowed(ReportType type, Work work) {
        return switch (work.getStatus()) {
            case AWARDED -> BEFORE_START.contains(type);
            case IN_PROGRESS -> true;
            case COMPLETED, ABANDONED -> AFTER_FINISH.contains(type);
        };
    }

    /** Returns null when the form has errors, so the page can show them. */
    public Report create(AppUser me, Long workId, ReportForm form, boolean submit, BindingResult errors) {
        Work work = access.workOfEngineer(me, workId);
        Report report = new Report();
        report.setWork(work);
        report.setType(form.getType());
        return save(me, report, form, submit, errors);
    }

    public Report update(AppUser me, Long reportId, ReportForm form, boolean submit, BindingResult errors) {
        Report report = editable(me, reportId);
        form.setType(report.getType());
        return save(me, report, form, submit, errors);
    }

    @Transactional(readOnly = true)
    public Report editable(AppUser me, Long reportId) {
        Report report = access.report(me, reportId);
        if (!access.isEngineerOf(me, report.getWork())) {
            throw new NotFoundException();
        }
        if (!report.isEditable()) {
            throw new RuleException("This report was submitted and can no longer be edited.");
        }
        return report;
    }

    public Long removeEvidence(AppUser me, Long evidenceId) {
        EvidenceFile file = access.evidence(me, evidenceId);
        if (file.getReport() == null) {
            throw new NotFoundException();
        }
        Report report = editable(me, file.getReport().getId());
        evidence.remove(file);
        audit.record("Removed evidence from draft", "Report", report.getId(), file.getOriginalName(), null);
        return report.getId();
    }

    @Transactional(readOnly = true)
    public List<EvidenceFile> evidenceOf(Collection<Report> found) {
        return found.isEmpty() ? List.of()
                : evidenceFiles.findByReportIdInOrderByIdDesc(found.stream().map(Report::getId).toList());
    }

    /** Fills the form again when a draft or returned report is opened. */
    public static ReportForm toForm(Report report, List<Defect> fixedHere) {
        ReportForm form = new ReportForm();
        form.setType(report.getType());
        form.setEventDate(report.getEventDate());
        form.setCause(report.getCause());
        form.setDescription(report.getDescription());
        form.setInspectionResult(report.getInspectionResult());
        form.setNotes(report.getNotes());
        form.setDelayDays(report.getDelayDays());
        form.setExtraDays(report.getExtraDays());
        form.setReason(report.getType() == ReportType.DELAY ? report.getDelayReason() : report.getExtensionReason());
        form.setPenaltyAmount(report.getPenaltyAmount());
        form.setPenaltyReason(report.getPenaltyReason());
        form.setOrderNumber(report.getOrderNumber());
        for (Defect defect : report.getDefects()) {
            DefectForm row = new DefectForm();
            row.setCategory(defect.getCategory());
            row.setSeverity(defect.getSeverity());
            row.setCause(defect.getCause());
            row.setDescription(defect.getDescription());
            row.setFixDueDate(defect.getFixDueDate());
            form.getDefects().add(row);
        }
        form.getFixedDefects().addAll(fixedHere.stream().map(Defect::getId).toList());
        return form;
    }

    private Report save(AppUser me, Report report, ReportForm form, boolean submit, BindingResult errors) {
        Work work = report.getWork();
        if (!isAllowed(report.getType(), work)) {
            throw new RuleException("This report cannot be added while the work is "
                    + work.getStatus().label().toLowerCase() + ".");
        }
        long storedFiles = report.getId() == null ? 0 : evidenceFiles.countByReportId(report.getId());
        validator.check(form, work, storedFiles, submit, errors);
        if (submit && ENDS_WORK.contains(report.getType())
                && reports.existsByWorkIdAndTypeInAndStatus(work.getId(), ENDS_WORK, ReportStatus.SUBMITTED)) {
            errors.reject("waiting", "A completion or abandonment report for this work is already waiting for review.");
        }
        if (errors.hasErrors()) {
            return null;
        }

        User engineer = users.getReferenceById(me.id());
        report.setCreatedBy(engineer);
        copy(form, report);
        report.setStatus(submit ? ReportStatus.SUBMITTED : keepReturned(report));
        reports.save(report);
        copyFixedDefects(form, report);
        evidence.storeForReport(EvidenceService.chosen(form.getFiles()), report, engineer);

        audit.record(submit ? "Submitted report" : "Saved draft", "Report", report.getId(), null,
                report.getType().label() + ": " + report.summary());
        if (submit) {
            notifications.tell(work.getBlock().getReviewingOfficer(), report.getType().label()
                    + " report waiting for review: " + work.getTitle() + ".", "/verification?id=" + report.getId());
        }
        return report;
    }

    private static ReportStatus keepReturned(Report report) {
        return report.getStatus() == ReportStatus.RETURNED ? ReportStatus.RETURNED : ReportStatus.DRAFT;
    }

    private static void copy(ReportForm form, Report report) {
        report.setEventDate(form.getEventDate() == null ? IndiaTime.today() : form.getEventDate());
        report.setDescription(clean(form.getDescription()));
        switch (report.getType()) {
            case INSPECTION -> {
                report.setInspectionResult(form.getInspectionResult());
                report.setNotes(clean(form.getNotes()));
                report.getDefects().clear();
                form.getDefects().stream()
                        .filter(row -> row != null && !row.isBlank())
                        .map(ReportService::toDefect)
                        .forEach(report::addDefect);
            }
            case DELAY -> {
                report.setDelayDays(form.getDelayDays());
                report.setDelayReason(form.getReason());
                report.setCause(form.getCause());
            }
            case EXTENSION -> {
                report.setExtraDays(form.getExtraDays());
                report.setExtensionReason(form.getReason());
                report.setCause(form.getCause());
            }
            case PENALTY -> {
                report.setPenaltyAmount(form.getPenaltyAmount());
                report.setPenaltyReason(clean(form.getPenaltyReason()));
                report.setOrderNumber(clean(form.getOrderNumber()));
                report.setCause(Cause.CONTRACTOR);
            }
            case COMPLETION -> { }
            case ABANDONMENT -> report.setCause(form.getCause());
        }
    }

    private static Defect toDefect(DefectForm row) {
        Defect defect = new Defect();
        defect.setCategory(row.getCategory());
        defect.setSeverity(row.getSeverity());
        defect.setCause(row.getCause() == null ? Cause.CONTRACTOR : row.getCause());
        defect.setDescription(clean(row.getDescription()));
        defect.setFixDueDate(row.getFixDueDate());
        return defect;
    }

    // Only defects from the list offered to the engineer are accepted.
    private void copyFixedDefects(ReportForm form, Report report) {
        if (report.getType() != ReportType.INSPECTION) {
            return;
        }
        for (Defect defect : defects.findFixable(report.getWork().getId(), report.getId())) {
            boolean fixed = form.getFixedDefects().contains(defect.getId());
            defect.setFixReport(fixed ? report : null);
            defect.setFixedOn(fixed ? report.getEventDate() : null);
        }
    }

    private static String clean(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
