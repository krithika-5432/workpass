package org.drda.passport.trail;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.drda.passport.audit.AuditLog;
import org.drda.passport.audit.AuditLogRepository;
import org.drda.passport.dispute.Dispute;
import org.drda.passport.report.Report;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The public side of the audit log for one record. Everyone who may open the
 * record sees the same steps. Private text, such as a returned report's reason
 * or the messages in a dispute, is not repeated here.
 */
@Service
@Transactional(readOnly = true)
public class RecordTrail {

    private record Shown(String label, String icon) {
    }

    /** Actions of the audit log that belong to the trail, and the words used for them. */
    private static final Map<String, Shown> SHOWN = Map.of(
            "Submitted report", new Shown("Submitted", "send"),
            "Verified report", new Shown("Verified", "shield-check"),
            "Returned report", new Shown("Returned for correction", "arrow-back-up"),
            "Replied to record", new Shown("Contractor replied", "message-report"),
            "Raised dispute", new Shown("Disputed", "flag"),
            "Started dispute review", new Shown("Dispute review started", "eye"),
            "Accepted dispute", new Shown("Dispute accepted, record corrected", "gavel"),
            "Rejected dispute", new Shown("Dispute rejected, record stays", "gavel"));

    private final AuditLogRepository logs;

    public RecordTrail(AuditLogRepository logs) {
        this.logs = logs;
    }

    /** "dispute" may be null. For a corrected record, pass the first version's dispute. */
    public List<TrailStep> of(Report report, Dispute dispute) {
        Report first = report.getCorrects() == null ? report : report.getCorrects();
        Stream<AuditLog> steps = logs.findByRecordTypeAndRecordIdOrderById("Report", first.getId()).stream();
        if (dispute != null) {
            steps = Stream.concat(steps,
                    logs.findByRecordTypeAndRecordIdOrderById("Dispute", dispute.getId()).stream());
        }
        return steps.filter(entry -> SHOWN.containsKey(entry.getAction()))
                .sorted(Comparator.comparing(AuditLog::getCreatedAt).thenComparing(AuditLog::getId))
                .map(entry -> step(entry, dispute))
                .toList();
    }

    private static TrailStep step(AuditLog entry, Dispute dispute) {
        Shown shown = SHOWN.get(entry.getAction());
        boolean decision = entry.getAction().equals("Accepted dispute") || entry.getAction().equals("Rejected dispute");
        return new TrailStep(entry.getCreatedAt(),
                entry.getUser() == null ? "System" : entry.getUser().getName(),
                entry.getUser() == null ? "" : entry.getUser().getRole().label(),
                shown.label(), shown.icon(), decision ? "Reason: " + dispute.getDecisionReason() : null);
    }
}
