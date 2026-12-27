package org.drda.passport.dispute;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.drda.passport.audit.AuditService;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.RuleException;
import org.drda.passport.evidence.EvidenceService;
import org.drda.passport.notification.NotificationService;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.Role;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.AccessPolicy;
import org.drda.passport.work.Work;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class DisputeService {

    public static final int DAYS_TO_DISPUTE = 15;
    private static final int MAX_TEXT = 3000;

    private final DisputeRepository disputes;
    private final MessageRepository messages;
    private final UserRepository users;
    private final AccessPolicy access;
    private final EvidenceService evidence;
    private final RecordCorrector corrector;
    private final ScoreService scores;
    private final AuditService audit;
    private final NotificationService notifications;

    public DisputeService(DisputeRepository disputes, MessageRepository messages, UserRepository users,
                          AccessPolicy access, EvidenceService evidence, RecordCorrector corrector,
                          ScoreService scores, AuditService audit, NotificationService notifications) {
        this.disputes = disputes;
        this.messages = messages;
        this.users = users;
        this.access = access;
        this.evidence = evidence;
        this.corrector = corrector;
        this.scores = scores;
        this.audit = audit;
        this.notifications = notifications;
    }

    // ---- What pages need to know

    @Transactional(readOnly = true)
    public Map<Long, Dispute> byReport(Collection<Report> reports) {
        if (reports.isEmpty()) {
            return Map.of();
        }
        return disputes.findByReportIdIn(reports.stream().map(Report::getId).toList()).stream()
                .collect(Collectors.toMap(dispute -> dispute.getReport().getId(), Function.identity()));
    }

    /** The last day to raise a dispute. Null if the report is not verified. */
    public LocalDate lastDay(Report report) {
        return report.getStatus() != ReportStatus.VERIFIED ? null
                : report.getVerifiedAt().toLocalDate().plusDays(DAYS_TO_DISPUTE);
    }

    @Transactional(readOnly = true)
    public boolean canRaise(AppUser me, Report report) {
        return me.is(Role.CONTRACTOR) && reasonNotToRaise(report) == null;
    }

    @Transactional(readOnly = true)
    public List<RecordMessage> replies(Long reportId) {
        return messages.findByReportIdAndDisputeIsNullOrderById(reportId);
    }

    /** The officer who verified the record must not judge a dispute about it. */
    public boolean canDecide(AppUser me, Dispute dispute) {
        return me.is(Role.REVIEWING_OFFICER) && !dispute.getStatus().isDecided()
                && !dispute.getReport().getVerifiedBy().getId().equals(me.id());
    }

    // ---- What the contractor does

    public void replyToRecord(AppUser me, Long reportId, String body) {
        Report report = access.report(me, reportId);
        String text = checkText(body, "Write your reply.");
        addMessage(me, report, null, text, List.of());
        audit.record("Replied to record", "Report", reportId, null, text);
        notifications.tell(report.getCreatedBy(), "The contractor replied to a record: "
                + report.getWork().getTitle() + ".", "/reports/" + reportId);
    }

    public Dispute raise(AppUser me, Long reportId, String explanation, List<MultipartFile> files) {
        Report report = access.report(me, reportId);
        String problem = reasonNotToRaise(report);
        if (problem != null) {
            throw new RuleException(problem);
        }
        String text = checkText(explanation, "Explain why the record is wrong.");

        Dispute dispute = new Dispute();
        dispute.setReport(report);
        dispute.setRaisedBy(users.getReferenceById(me.id()));
        dispute.setExplanation(text);
        disputes.save(dispute);
        addMessage(me, report, dispute, text, files);

        // From now until the decision, this record cannot lower the score.
        scores.recalculate(report.getWork().getContractor().getId());

        Work work = report.getWork();
        audit.record("Raised dispute", "Dispute", dispute.getId(), null, text);
        notifications.tell(report.getCreatedBy(), "A record you wrote is disputed: " + work.getTitle() + ".",
                link(dispute));
        users.findByRoleAndActiveTrueOrderByName(Role.REVIEWING_OFFICER).stream()
                .filter(officer -> !officer.getId().equals(report.getVerifiedBy().getId()))
                .forEach(officer -> notifications.tell(officer,
                        "A dispute needs a decision: " + work.getTitle() + ".", link(dispute)));
        return dispute;
    }

    /** The contractor and the engineer can both answer while the dispute is open. */
    public void answer(AppUser me, Long id, String body, List<MultipartFile> files) {
        Dispute dispute = access.dispute(me, id);
        checkUndecided(dispute);
        String text = checkText(body, "Write your answer.");
        addMessage(me, dispute.getReport(), dispute, text, files);
        audit.record("Answered in dispute", "Dispute", id, null, text);
        notifications.tell(dispute.getDecidedBy(), "New answer in a dispute: "
                + dispute.getReport().getWork().getTitle() + ".", link(dispute));
    }

    // ---- What the deciding officer does

    /** The officer who starts the review is the one who decides it. Another officer can take it over. */
    public void startReview(AppUser me, Long id) {
        Dispute dispute = decidable(me, id);
        String before = dispute.getDecidedBy() == null ? DisputeStatus.OPEN.label()
                : "Reviewed by " + dispute.getDecidedBy().getName();
        dispute.setStatus(DisputeStatus.UNDER_REVIEW);
        dispute.setDecidedBy(users.getReferenceById(me.id()));
        audit.record("Started dispute review", "Dispute", id, before, "Reviewed by " + me.name());
        tellBothSides(dispute, "Your dispute is being reviewed", "A dispute is being reviewed");
    }

    public void askForInformation(AppUser me, Long id, String question) {
        Dispute dispute = reviewedByMe(me, id);
        String text = checkText(question, "Write what you need to know.");
        addMessage(me, dispute.getReport(), dispute, text, List.of());
        audit.record("Asked for information", "Dispute", id, null, text);
        tellBothSides(dispute, "The officer asked a question about your dispute",
                "The officer asked a question about a dispute");
    }

    public void reject(AppUser me, Long id, String reason) {
        Dispute dispute = reviewedByMe(me, id);
        close(dispute, DisputeStatus.REJECTED, reason);
        audit.record("Rejected dispute", "Dispute", id, DisputeStatus.UNDER_REVIEW.label(), reason.trim());
        tellBothSides(dispute, "Your dispute was rejected, so the record counts again",
                "A dispute was rejected, so the record counts again");
        scores.recalculate(dispute.getReport().getWork().getContractor().getId());
    }

    /** Corrects the record, keeps the original for history, and recalculates the score. */
    public void accept(AppUser me, Long id, String reason, Correction correction) {
        Dispute dispute = reviewedByMe(me, id);
        close(dispute, DisputeStatus.ACCEPTED, reason);
        Report original = dispute.getReport();
        String before = RecordCorrector.describe(original);
        Report corrected = corrector.correct(original, correction, users.getReferenceById(me.id()));
        audit.record("Accepted dispute", "Dispute", id, before,
                corrected == null ? "Record withdrawn" : RecordCorrector.describe(corrected));
        tellBothSides(dispute, "Your dispute was accepted and the record was corrected",
                "A dispute was accepted and the record was corrected");
        scores.recalculate(original.getWork().getContractor().getId());
    }

    private void close(Dispute dispute, DisputeStatus status, String reason) {
        dispute.setDecisionReason(checkText(reason, "Write the reason for your decision."));
        dispute.setStatus(status);
        dispute.setDecidedAt(IndiaTime.now());
    }

    private Dispute reviewedByMe(AppUser me, Long id) {
        Dispute dispute = decidable(me, id);
        if (dispute.getDecidedBy() == null || !dispute.getDecidedBy().getId().equals(me.id())) {
            throw new RuleException("Start the review before you decide this dispute.");
        }
        return dispute;
    }

    private Dispute decidable(AppUser me, Long id) {
        Dispute dispute = access.dispute(me, id);
        checkUndecided(dispute);
        if (!canDecide(me, dispute)) {
            throw new RuleException("You verified this record, so another officer must decide its dispute.");
        }
        return dispute;
    }

    private static void checkUndecided(Dispute dispute) {
        if (dispute.getStatus().isDecided()) {
            throw new RuleException("This dispute has already been decided.");
        }
    }

    private String reasonNotToRaise(Report report) {
        if (!report.counts() || report.getCorrects() != null) {
            return "This record cannot be disputed.";
        }
        if (disputes.existsByReportId(report.getId())) {
            return "This record has already been disputed.";
        }
        if (IndiaTime.today().isAfter(lastDay(report))) {
            return "The " + DAYS_TO_DISPUTE + " days for disputing this record have ended.";
        }
        return null;
    }

    private void addMessage(AppUser me, Report report, Dispute dispute, String text, List<MultipartFile> files) {
        User author = users.getReferenceById(me.id());
        RecordMessage message = new RecordMessage();
        message.setReport(report);
        message.setDispute(dispute);
        message.setAuthor(author);
        message.setBody(text);
        messages.save(message);
        evidence.storeForMessage(EvidenceService.chosen(files), message, author);
    }

    private void tellBothSides(Dispute dispute, String toContractor, String toEngineer) {
        Work work = dispute.getReport().getWork();
        notifications.tellContractor(work.getContractor(), toContractor + ": " + work.getTitle() + ".", link(dispute));
        notifications.tell(work.getEngineer(), toEngineer + ": " + work.getTitle() + ".", link(dispute));
    }

    private static String checkText(String text, String messageIfEmpty) {
        if (text == null || text.isBlank()) {
            throw new RuleException(messageIfEmpty);
        }
        if (text.length() > MAX_TEXT) {
            throw new RuleException("Use " + MAX_TEXT + " characters or fewer.");
        }
        return text.trim();
    }

    private static String link(Dispute dispute) {
        return "/disputes/" + dispute.getId();
    }
}
