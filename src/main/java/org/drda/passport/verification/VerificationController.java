package org.drda.passport.verification;

import java.util.List;

import org.drda.passport.evidence.EvidenceRepository;
import org.drda.passport.report.DefectRepository;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.user.AppUser;
import org.drda.passport.work.AccessPolicy;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/verification")
public class VerificationController {

    private final VerificationService service;
    private final ReportRepository reports;
    private final EvidenceRepository evidence;
    private final DefectRepository defects;
    private final AccessPolicy access;

    public VerificationController(VerificationService service, ReportRepository reports,
                                  EvidenceRepository evidence, DefectRepository defects, AccessPolicy access) {
        this.service = service;
        this.reports = reports;
        this.evidence = evidence;
        this.defects = defects;
        this.access = access;
    }

    @GetMapping
    public String inbox(@AuthenticationPrincipal AppUser me, @RequestParam(required = false) Long id, Model model) {
        List<Report> waiting = reports.findWaiting(me.id());
        model.addAttribute("waiting", waiting);
        Report selected = id != null ? access.reportToReview(me, id) : waiting.stream().findFirst().orElse(null);
        model.addAttribute("report", selected);
        if (selected != null) {
            model.addAttribute("undecided", selected.getStatus() == ReportStatus.SUBMITTED);
            model.addAttribute("evidence", evidence.findByReportIdOrderById(selected.getId()));
            model.addAttribute("fixedDefects", defects.findByFixReportId(selected.getId()));
            model.addAttribute("lateDays", service.unexplainedLateDays(selected));
        }
        return "verification/inbox";
    }

    @PostMapping("/{id}/verify")
    public String verify(@AuthenticationPrincipal AppUser me, @PathVariable Long id, @RequestParam long version,
                         @RequestParam(required = false) String lateExplanation, RedirectAttributes flash) {
        service.verify(me, id, version, lateExplanation);
        flash.addFlashAttribute("success", "The report was verified. The contractor has been notified.");
        return "redirect:/verification";
    }

    @PostMapping("/{id}/return")
    public String returnReport(@AuthenticationPrincipal AppUser me, @PathVariable Long id,
                               @RequestParam long version, @RequestParam String reason, RedirectAttributes flash) {
        service.returnReport(me, id, version, reason);
        flash.addFlashAttribute("success", "The report was returned to the engineer.");
        return "redirect:/verification";
    }
}
