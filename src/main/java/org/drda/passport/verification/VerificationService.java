package org.drda.passport.verification;

import java.time.temporal.ChronoUnit;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.IndianFormat;
import org.drda.passport.common.RuleException;
import org.drda.passport.dispute.DisputeService;
import org.drda.passport.notification.NotificationService;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.report.ReportType;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.AccessPolicy;
import org.drda.passport.work.Work;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The reviewing officer's decision. The report, the work, the score, the audit
 * entry and the notifications are saved together, or none of them is.
 */
@Service
@Transactional
public class VerificationService {

    private final ReportRepository reports;
    private final UserRepository users;
    private final AccessPolicy access;
    private final WorkEffects effects;
    private final ScoreService scores;
    private final AuditService audit;
    private final NotificationService notifications;

    public VerificationService(ReportRepository reports, UserRepository users, AccessPolicy access,
                               WorkEffects effects, ScoreService scores, AuditService audit,
                               NotificationService notifications) {
        this.reports = reports;
        this.users = users;
        this.access = access;
        this.effects = effects;
        this.scores = scores;
        this.audit = audit;
        this.notifications = notifications;
    }

    public void verify(AppUser me, Long reportId, long versionSeen, String lateExplanation) {
        Report report = open(me, reportId, versionSeen);
        long unexplained = unexplainedLateDays(report);
        if (unexplained > 0 && (lateExplanation == null || lateExplanation.isBlank())) {
            throw new RuleException("Explain the " + unexplained + " late days that no verified delay report covers.");
        }

        report.setStatus(ReportStatus.VERIFIED);
        report.setVerifiedBy(users.getReferenceById(me.id()));
        report.setVerifiedAt(IndiaTime.now());
        report.setReturnReason(null);
        effects.apply(report);

        Work work = report.getWork();
        audit.record("Verified report", "Report", reportId, ReportStatus.SUBMITTED.label(),
                unexplained > 0 ? "Verified. Late days explained: " + lateExplanation.trim() : "Verified");
        String link = "/reports/" + reportId;
        notifications.tell(report.getCreatedBy(), "Your " + name(report) + " report was verified: "
                + work.getTitle() + ".", link);
        notifications.tellContractor(work.getContractor(), "New verified record (" + name(report) + ") for "
                + work.getTitle() + ". You can dispute it until "
                + new IndianFormat().date(IndiaTime.today().plusDays(DisputeService.DAYS_TO_DISPUTE)) + ".", link);
        scores.recalculate(work.getContractor().getId());
    }

    public void returnReport(AppUser me, Long reportId, long versionSeen, String reason) {
        Report report = open(me, reportId, versionSeen);
        if (reason == null || reason.isBlank()) {
            throw new RuleException("Write what the engineer needs to correct.");
        }
        if (reason.length() > 1000) {
            throw new RuleException("Use 1000 characters or fewer for the reason.");
        }
        report.setStatus(ReportStatus.RETURNED);
        report.setReturnReason(reason.trim());
        audit.record("Returned report", "Report", reportId, ReportStatus.SUBMITTED.label(), reason.trim());
        notifications.tell(report.getCreatedBy(), "Your " + name(report) + " report was returned: "
                + report.getWork().getTitle() + ".", "/reports/" + reportId);
    }

    /** Days past the due date that verified delay reports do not account for. */
    @Transactional(readOnly = true)
    public long unexplainedLateDays(Report report) {
        if (report.getType() != ReportType.COMPLETION) {
            return 0;
        }
        Work work = report.getWork();
        long late = ChronoUnit.DAYS.between(work.getCurrentDueDate(), report.getEventDate());
        long covered = reports.findByWorkIdOrderByEventDateDescIdDesc(work.getId()).stream()
                .filter(other -> other.getType() == ReportType.DELAY && other.counts())
                .mapToLong(Report::getDelayDays)
                .sum();
        return Math.max(0, late - covered);
    }

    private Report open(AppUser me, Long reportId, long versionSeen) {
        Report report = access.reportToReview(me, reportId);
        if (report.getCreatedBy().getId().equals(me.id())) {
            throw new RuleException("You cannot decide a report that you wrote.");
        }
        if (report.getStatus() != ReportStatus.SUBMITTED) {
            throw new RuleException(RuleException.ALREADY_DECIDED);
        }
        if (report.getVersion() != versionSeen) {
            throw new RuleException("This report changed after you opened it. Read it again before deciding.");
        }
        return report;
    }

    private static String name(Report report) {
        return report.getType().label().toLowerCase();
    }
}
