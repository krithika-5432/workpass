package org.drda.passport.contractor;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;

import org.drda.passport.block.BlockRepository;
import org.drda.passport.common.IndianFormat;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.common.RuleException;
import org.drda.passport.dispute.Dispute;
import org.drda.passport.dispute.DisputeService;
import org.drda.passport.evidence.EvidenceFile;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportService;
import org.drda.passport.scoring.ContractorScore;
import org.drda.passport.scoring.Grade;
import org.drda.passport.risk.RiskService;
import org.drda.passport.scoring.ScoreExplainer;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.scoring.ScoreSnapshot;
import org.drda.passport.scoring.ScoreSnapshotRepository;
import org.drda.passport.scoring.WorkFacts;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.Role;
import org.drda.passport.work.AccessPolicy;
import org.drda.passport.work.WorkRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/contractors")
public class ContractorController {

    private static final List<String> CLASSES = List.of("Class I", "Class II", "Class III", "Class IV");
    private static final int MAX_COMPARED = 4;

    /** One column of the comparison. */
    public record Compared(Contractor contractor, ContractorScore result, int works, String value,
                           int delayDays, int defects) {
    }

    private final ContractorRepository contractors;
    private final ContractorService service;
    private final AccessPolicy access;
    private final ScoreService scores;
    private final ScoreSnapshotRepository snapshots;
    private final ReportRepository reports;
    private final ReportService reportService;
    private final WorkRepository works;
    private final DisputeService disputes;
    private final BlockRepository blocks;
    private final IndianFormat format;
    private final RiskService risks;

    public ContractorController(ContractorRepository contractors, ContractorService service, AccessPolicy access,
                                ScoreService scores, ScoreSnapshotRepository snapshots, ReportRepository reports,
                                ReportService reportService, WorkRepository works, DisputeService disputes,
                                BlockRepository blocks, IndianFormat format, RiskService risks) {
        this.contractors = contractors;
        this.service = service;
        this.access = access;
        this.scores = scores;
        this.snapshots = snapshots;
        this.reports = reports;
        this.reportService = reportService;
        this.works = works;
        this.disputes = disputes;
        this.blocks = blocks;
        this.format = format;
        this.risks = risks;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "") String contractorClass,
                       @RequestParam(defaultValue = "") String grade,
                       @RequestParam(required = false) Long blockId,
                       @RequestParam(defaultValue = "") String flag,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        boolean unscored = grade.equals("NONE");
        model.addAttribute("contractors", contractors.search(q.trim(), contractorClass,
                unscored || grade.isEmpty() ? null : gradeOf(grade), unscored, blockId, flag,
                PageRequest.of(Math.max(page, 0), 15)));
        model.addAttribute("classes", contractors.findClasses());
        model.addAttribute("grades", Grade.values());
        model.addAttribute("blocks", blocks.findAllByOrderByName());
        return "contractors/list";
    }

    @GetMapping("/{id}")
    public String passport(@AuthenticationPrincipal AppUser me, @PathVariable Long id,
                           @RequestParam(defaultValue = "0") int page, Model model) {
        Contractor contractor = access.contractor(me, id);
        ScoreSnapshot snapshot = snapshot(id);
        Page<Report> timeline = reports.findTimeline(id, PageRequest.of(Math.max(page, 0), 10));
        List<Report> verified = reports.findVerified(id);
        List<ScoreSnapshot> history = snapshots.findByContractorIdOrderByCalculatedAtAscIdAsc(id).stream()
                .filter(old -> old.getScore() != null)
                .toList();
        List<EvidenceFile> evidence = reportService.evidenceOf(verified);

        model.addAttribute("contractor", contractor);
        model.addAttribute("snapshot", snapshot);
        model.addAttribute("result", scores.read(snapshot));
        model.addAttribute("history", history);
        model.addAttribute("chartLabels", String.join("|",
                history.stream().map(old -> format.date(old.getCalculatedAt().toLocalDate())).toList()));
        model.addAttribute("chartValues", String.join("|",
                history.stream().map(old -> old.getScore().toPlainString()).toList()));
        model.addAttribute("works", works.findByContractorIdOrderByIdAsc(id));
        model.addAttribute("timeline", timeline);
        model.addAttribute("disputes", disputes.byReport(verified));
        model.addAttribute("underDispute", heldBack(verified));
        model.addAttribute("disputable", timeline.stream()
                .filter(report -> disputes.canRaise(me, report)).map(Report::getId).toList());
        model.addAttribute("evidence", evidence);
        // Alerts are for officials. The contractor sees the flags and the reasons behind the score.
        model.addAttribute("alerts", me.is(Role.CONTRACTOR) ? List.of() : risks.of(contractor));
        return "contractors/passport";
    }

    @GetMapping("/{id}/score")
    public String score(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        ScoreSnapshot snapshot = snapshot(access.contractor(me, id).getId());
        model.addAttribute("contractor", snapshot.getContractor());
        model.addAttribute("snapshot", snapshot);
        model.addAttribute("result", scores.read(snapshot));
        model.addAttribute("rules", snapshot.getScoringVersion().getRules());
        model.addAttribute("reasons", ScoreExplainer.explain(scores.read(snapshot)));
        model.addAttribute("underDispute", heldBack(reports.findVerified(id)));
        return "contractors/score";
    }

    @GetMapping("/compare")
    public String compare(@AuthenticationPrincipal AppUser me,
                          @RequestParam(name = "ids", required = false) List<Long> ids, Model model) {
        List<Long> chosen = ids == null ? List.of()
                : ids.stream().filter(id -> id != null).distinct().limit(MAX_COMPARED).toList();
        model.addAttribute("chosen", chosen);
        model.addAttribute("contractors", contractors.findAllByOrderByName());
        model.addAttribute("columns", chosen.size() < 2 ? List.of()
                : chosen.stream().map(id -> compared(access.contractor(me, id))).toList());
        return "contractors/compare";
    }

    @GetMapping("/new")
    public String add(Model model) {
        model.addAttribute("form", new ContractorForm("", "", "", ""));
        return form(model, null);
    }

    @PostMapping("/new")
    public String create(@Valid @ModelAttribute("form") ContractorForm form, BindingResult errors, Model model,
                         RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                Contractor contractor = service.create(form);
                flash.addFlashAttribute("success", contractor.getName() + " was added.");
                return "redirect:/contractors/" + contractor.getId();
            } catch (RuleException e) {
                errors.rejectValue("registrationNumber", "rule", e.getMessage());
            }
        }
        return form(model, null);
    }

    @GetMapping("/{id}/edit")
    public String edit(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Contractor contractor = access.contractor(me, id);
        model.addAttribute("form", new ContractorForm(contractor.getName(), contractor.getNameTamil(),
                contractor.getRegistrationNumber(), contractor.getContractorClass()));
        return form(model, contractor);
    }

    @PostMapping("/{id}/edit")
    public String update(@AuthenticationPrincipal AppUser me, @PathVariable Long id,
                         @Valid @ModelAttribute("form") ContractorForm form, BindingResult errors, Model model,
                         RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                service.update(id, form);
                flash.addFlashAttribute("success", "The contractor was saved.");
                return "redirect:/contractors/" + id;
            } catch (RuleException e) {
                errors.rejectValue("registrationNumber", "rule", e.getMessage());
            }
        }
        return form(model, access.contractor(me, id));
    }

    /** Records under dispute. They do not count until an officer decides. */
    private List<Report> heldBack(List<Report> verified) {
        return disputes.byReport(verified).values().stream()
                .filter(dispute -> !dispute.getStatus().isDecided()).map(Dispute::getReport).toList();
    }

    private Compared compared(Contractor contractor) {
        List<WorkFacts> facts = scores.facts(contractor.getId());
        BigDecimal value = facts.stream().map(WorkFacts::contractValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Compared(contractor, scores.read(snapshot(contractor.getId())), facts.size(), format.money(value),
                facts.stream().flatMap(work -> work.delays().stream()).mapToInt(WorkFacts.Delay::days).sum(),
                facts.stream().mapToInt(work -> work.defects().size()).sum());
    }

    private ScoreSnapshot snapshot(Long contractorId) {
        return snapshots.findByContractorIdAndCurrentTrue(contractorId).orElseThrow(NotFoundException::new);
    }

    private static Grade gradeOf(String name) {
        try {
            return Grade.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String form(Model model, Contractor contractor) {
        model.addAttribute("contractor", contractor);
        model.addAttribute("classes", CLASSES);
        return "contractors/form";
    }
}
