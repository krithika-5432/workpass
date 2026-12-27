package org.drda.passport.dashboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.drda.passport.audit.AuditLogRepository;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.dispute.DisputeRepository;
import org.drda.passport.dispute.DisputeService;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.risk.RiskService;
import org.drda.passport.scoring.Grade;
import org.drda.passport.scoring.ScoreSnapshot;
import org.drda.passport.scoring.ScoreSnapshotRepository;
import org.drda.passport.summary.SummaryFilter;
import org.drda.passport.summary.SummaryService;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.UserRepository;
import org.drda.passport.work.WorkFilter;
import org.drda.passport.work.WorkService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The first page after sign-in. Each number links to the list it was counted from. */
@Controller
public class DashboardController {

    public record Figure(String value, String label, String href, String icon) {
    }

    public record GradeCount(String label, String key, long count) {
    }

    private static final Pageable FIRST_FEW = PageRequest.of(0, 6);

    private final UserRepository users;
    private final ContractorRepository contractors;
    private final WorkService works;
    private final ReportRepository reports;
    private final DisputeRepository disputes;
    private final DisputeService disputeService;
    private final ScoreSnapshotRepository snapshots;
    private final SummaryService summaries;
    private final AuditLogRepository audit;
    private final RiskService risks;

    public DashboardController(UserRepository users, ContractorRepository contractors, WorkService works,
                               ReportRepository reports, DisputeRepository disputes, DisputeService disputeService,
                               ScoreSnapshotRepository snapshots, SummaryService summaries,
                               AuditLogRepository audit, RiskService risks) {
        this.users = users;
        this.contractors = contractors;
        this.works = works;
        this.reports = reports;
        this.disputes = disputes;
        this.disputeService = disputeService;
        this.snapshots = snapshots;
        this.summaries = summaries;
        this.audit = audit;
        this.risks = risks;
    }

    @GetMapping("/dashboard")
    public String show(@AuthenticationPrincipal AppUser me, Model model) {
        List<Figure> figures = switch (me.role()) {
            case ADMIN -> admin(me, model);
            case FIELD_ENGINEER -> engineer(me, model);
            case REVIEWING_OFFICER -> reviewingOfficer(me, model);
            case DECISION_OFFICER -> decisionOfficer(me, model);
            case CONTRACTOR -> contractor(me, model);
        };
        model.addAttribute("figures", figures);
        return "dashboard/index";
    }

    private List<Figure> admin(AppUser me, Model model) {
        model.addAttribute("changes", audit.search("", "", null, null, null, PageRequest.of(0, 8)));
        return List.of(
                figure(users.count(), "Users", "/admin/users", "users"),
                figure(contractors.count(), "Contractors", "/contractors", "building-community"),
                figure(countWorks(me, new WorkFilter("", null, null, "", false, null)), "Works", "/works", "road"),
                figure(countWorks(me, WorkFilter.activeOnly()), "Works not finished", "/works?active=true", "backhoe"));
    }

    private List<Figure> engineer(AppUser me, Model model) {
        model.addAttribute("returned", reports.findOfEngineer(me.id(), ReportStatus.RETURNED, FIRST_FEW));
        model.addAttribute("dueSoon", works.search(me, WorkFilter.ofDue("soon"), FIRST_FEW));
        return List.of(
                figure(countWorks(me, WorkFilter.activeOnly()), "Assigned works not finished", "/works?active=true", "backhoe"),
                figure(reports.countByWorkEngineerIdAndStatus(me.id(), ReportStatus.RETURNED),
                        "Returned reports", "/reports?status=RETURNED", "arrow-back-up"),
                figure(reports.countByWorkEngineerIdAndStatus(me.id(), ReportStatus.DRAFT),
                        "Drafts", "/reports?status=DRAFT", "pencil"),
                figure(countWorks(me, WorkFilter.ofDue("soon")), "Works due in 30 days", "/works?due=soon", "calendar"));
    }

    private List<Figure> reviewingOfficer(AppUser me, Model model) {
        model.addAttribute("waiting", reports.findWaiting(me.id()).stream().limit(6).toList());
        model.addAttribute("overdue", works.search(me, WorkFilter.ofDue("overdue"), FIRST_FEW));
        return List.of(
                figure(reports.countWaiting(me.id()), "Reports waiting for review", "/verification", "clipboard-check"),
                figure(disputes.search(null, null, null, true, FIRST_FEW).getTotalElements(),
                        "Open disputes", "/disputes?waiting=true", "gavel"),
                figure(countWorks(me, WorkFilter.ofDue("overdue")), "Overdue works", "/works?due=overdue", "clock-exclamation"));
    }

    private List<Figure> decisionOfficer(AppUser me, Model model) {
        List<ScoreSnapshot> current = snapshots.findAllCurrent();
        List<ScoreSnapshot> flagged = current.stream().filter(ScoreSnapshot::isFlagged).toList();
        Map<Grade, Long> counts = current.stream().filter(snapshot -> snapshot.getGrade() != null)
                .collect(Collectors.groupingBy(ScoreSnapshot::getGrade, Collectors.counting()));
        long unscored = current.stream().filter(snapshot -> snapshot.getGrade() == null).count();

        List<GradeCount> grades = new ArrayList<>();
        for (Grade grade : Grade.values()) {
            grades.add(new GradeCount(grade.label(), grade.name(), counts.getOrDefault(grade, 0L)));
        }
        grades.add(new GradeCount("Not enough data", "NONE", unscored));

        model.addAttribute("grades", grades);
        model.addAttribute("flagged", flagged);
        model.addAttribute("delays", summaries.delaysByBlock(SummaryFilter.none()));
        return List.of(
                figure(current.size(), "Contractors", "/contractors", "building-community"),
                figure(flagged.size(), "Contractors with flags", "/contractors?flag=any", "flag"),
                figure(risks.all().stream().filter(listed -> listed.review() == null).count(),
                        "Alerts to review", "/alerts?state=open", "alert-triangle"),
                figure(countWorks(me, WorkFilter.ofDue("overdue")), "Overdue works", "/works?due=overdue", "clock-exclamation"));
    }

    private List<Figure> contractor(AppUser me, Model model) {
        ScoreSnapshot snapshot = snapshots.findByContractorIdAndCurrentTrue(me.contractorId()).orElseThrow();
        var since = IndiaTime.today().minusDays(DisputeService.DAYS_TO_DISPUTE);
        List<Report> recent = reports.findVerified(me.contractorId()).stream()
                .filter(report -> !report.getVerifiedAt().toLocalDate().isBefore(since))
                .toList();
        List<Report> disputable = recent.stream().filter(report -> disputeService.canRaise(me, report)).toList();
        model.addAttribute("disputable", disputable);
        model.addAttribute("lastDays", disputable.stream()
                .collect(Collectors.toMap(Report::getId, disputeService::lastDay)));

        String passport = "/contractors/" + me.contractorId();
        String score = snapshot.getScore() == null ? "None" : snapshot.getScore().stripTrailingZeros().toPlainString();
        return List.of(
                new Figure(score, snapshot.getScore() == null ? "Score: not enough data"
                        : "Score: " + snapshot.getGrade().label(), passport + "/score", "scale"),
                figure(countWorks(me, WorkFilter.activeOnly()), "Active works", "/works?active=true", "backhoe"),
                figure(recent.size(), "Records verified in the last 15 days", passport + "#timeline", "shield-check"),
                figure(disputes.search(me.contractorId(), null, null, true, FIRST_FEW).getTotalElements(),
                        "Open disputes", "/disputes?waiting=true", "gavel"));
    }

    private long countWorks(AppUser me, WorkFilter filter) {
        return works.search(me, filter, PageRequest.of(0, 1)).getTotalElements();
    }

    private static Figure figure(long value, String label, String href, String icon) {
        return new Figure(String.valueOf(value), label, href, icon);
    }
}
