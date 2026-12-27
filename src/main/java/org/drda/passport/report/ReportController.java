package org.drda.passport.report;

import java.util.List;

import org.drda.passport.ai.DefectSuggester;
import org.drda.passport.common.RuleException;
import org.drda.passport.dispute.DisputeService;
import org.drda.passport.evidence.EvidenceRepository;
import org.drda.passport.trail.RecordTrail;
import org.drda.passport.user.AppUser;
import org.drda.passport.work.AccessPolicy;
import org.drda.passport.work.Work;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ReportController {

    private final ReportService service;
    private final ReportRepository reports;
    private final DefectRepository defects;
    private final EvidenceRepository evidence;
    private final AccessPolicy access;
    private final DisputeService disputes;
    private final DefectSuggester suggester;
    private final RecordTrail trail;

    public ReportController(ReportService service, ReportRepository reports, DefectRepository defects,
                            EvidenceRepository evidence, AccessPolicy access, DisputeService disputes,
                            DefectSuggester suggester, RecordTrail trail) {
        this.service = service;
        this.reports = reports;
        this.defects = defects;
        this.evidence = evidence;
        this.access = access;
        this.disputes = disputes;
        this.suggester = suggester;
        this.trail = trail;
    }

    /** The engineer's own reports. Other roles get an empty list. */
    @GetMapping("/reports")
    public String mine(@AuthenticationPrincipal AppUser me, @RequestParam(required = false) ReportStatus status,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("reports", reports.findOfEngineer(me.id(), status, PageRequest.of(Math.max(page, 0), 15)));
        model.addAttribute("statuses", ReportStatus.values());
        return "reports/list";
    }

    @GetMapping("/reports/{id}")
    public String show(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Report report = access.report(me, id);
        model.addAttribute("report", report);
        model.addAttribute("evidence", evidence.findByReportIdOrderById(id));
        model.addAttribute("fixedDefects", defects.findByFixReportId(id));
        model.addAttribute("dispute", disputes.byReport(List.of(report)).get(id));
        // A corrected record tells the story from its first version.
        Report first = report.getCorrects() == null ? report : report.getCorrects();
        model.addAttribute("trail", trail.of(report, disputes.byReport(List.of(first)).get(first.getId())));
        model.addAttribute("canDispute", disputes.canRaise(me, report));
        model.addAttribute("lastDisputeDay", disputes.lastDay(report));
        model.addAttribute("replies", disputes.replies(id));
        model.addAttribute("canEdit", report.isEditable() && access.isEngineerOf(me, report.getWork()));
        return "reports/view";
    }

    @PostMapping("/reports/{id}/reply")
    public String reply(@AuthenticationPrincipal AppUser me, @PathVariable Long id, @RequestParam String body,
                        RedirectAttributes flash) {
        disputes.replyToRecord(me, id, body);
        flash.addFlashAttribute("success", "Your reply was added.");
        return "redirect:/reports/" + id;
    }

    @GetMapping("/works/{workId}/reports/new")
    public String add(@AuthenticationPrincipal AppUser me, @PathVariable Long workId,
                      @RequestParam ReportType type, Model model) {
        Work work = access.workOfEngineer(me, workId);
        if (!service.isAllowed(type, work)) {
            throw new RuleException("This report cannot be added while the work is "
                    + work.getStatus().label().toLowerCase() + ".");
        }
        ReportForm form = new ReportForm();
        form.setType(type);
        model.addAttribute("form", form);
        return form(model, work, null, form);
    }

    @PostMapping("/works/{workId}/reports/new")
    public String create(@AuthenticationPrincipal AppUser me, @PathVariable Long workId,
                         @ModelAttribute("form") ReportForm form, BindingResult errors,
                         @RequestParam String action, Model model, RedirectAttributes flash) {
        boolean submit = action.equals("submit");
        Report saved = service.create(me, workId, form, submit, errors);
        if (saved == null) {
            return form(model, access.workOfEngineer(me, workId), null, form);
        }
        return done(saved, submit, flash);
    }

    @GetMapping("/reports/{id}/edit")
    public String edit(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Report report = service.editable(me, id);
        ReportForm form = ReportService.toForm(report, defects.findByFixReportId(id));
        model.addAttribute("form", form);
        return form(model, report.getWork(), report, form);
    }

    @PostMapping("/reports/{id}/edit")
    public String update(@AuthenticationPrincipal AppUser me, @PathVariable Long id,
                         @ModelAttribute("form") ReportForm form, BindingResult errors,
                         @RequestParam String action, Model model, RedirectAttributes flash) {
        boolean submit = action.equals("submit");
        Report saved = service.update(me, id, form, submit, errors);
        if (saved == null) {
            Report report = service.editable(me, id);
            return form(model, report.getWork(), report, form);
        }
        return done(saved, submit, flash);
    }

    private String form(Model model, Work work, Report report, ReportForm form) {
        if (form.getType() == ReportType.INSPECTION && form.getDefects().isEmpty()) {
            form.getDefects().add(new DefectForm());
        }
        Long reportId = report == null ? null : report.getId();
        model.addAttribute("work", work);
        model.addAttribute("report", report);
        model.addAttribute("results", InspectionResult.values());
        model.addAttribute("categories", DefectCategory.values());
        model.addAttribute("severities", Severity.values());
        model.addAttribute("causes", Cause.values());
        model.addAttribute("reasons", DelayReason.values());
        model.addAttribute("fixable", defects.findFixable(work.getId(), reportId));
        model.addAttribute("evidence", reportId == null ? List.of() : evidence.findByReportIdOrderById(reportId));
        model.addAttribute("aiAvailable", suggester.isAvailable());
        return "reports/form";
    }

    private static String done(Report report, boolean submit, RedirectAttributes flash) {
        flash.addFlashAttribute("success", submit
                ? "The report was submitted for review." : "The draft was saved. Only you can see it.");
        return "redirect:/reports/" + report.getId();
    }
}
