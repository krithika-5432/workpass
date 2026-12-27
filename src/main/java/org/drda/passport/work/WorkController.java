package org.drda.passport.work;

import java.util.Arrays;
import java.util.List;

import jakarta.validation.Valid;

import org.drda.passport.block.BlockRepository;
import org.drda.passport.common.RuleException;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.dispute.DisputeService;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportService;
import org.drda.passport.report.ReportType;
import org.drda.passport.user.AppUser;
import org.drda.passport.user.Role;
import org.drda.passport.user.UserRepository;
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
@RequestMapping("/works")
public class WorkController {

    /** A tab on the work page. The type is empty for tabs that are not a list of reports. */
    public record Tab(String key, String label, ReportType type) {
    }

    private static final List<Tab> TABS = List.of(
            new Tab("overview", "Overview", null),
            new Tab("progress", "Progress", null),
            new Tab("inspections", "Inspections", ReportType.INSPECTION),
            new Tab("delays", "Delays", ReportType.DELAY),
            new Tab("extensions", "Extensions", ReportType.EXTENSION),
            new Tab("penalties", "Penalties", ReportType.PENALTY),
            new Tab("documents", "Documents", null),
            new Tab("history", "History", null));

    private final WorkService service;
    private final AccessPolicy access;
    private final ReportService reportService;
    private final ReportRepository reports;
    private final ProgressRepository progress;
    private final DisputeService disputes;
    private final ContractorRepository contractors;
    private final BlockRepository blocks;
    private final UserRepository users;

    public WorkController(WorkService service, AccessPolicy access, ReportService reportService,
                          ReportRepository reports, ProgressRepository progress, DisputeService disputes,
                          ContractorRepository contractors, BlockRepository blocks, UserRepository users) {
        this.service = service;
        this.access = access;
        this.reportService = reportService;
        this.reports = reports;
        this.progress = progress;
        this.disputes = disputes;
        this.contractors = contractors;
        this.blocks = blocks;
        this.users = users;
    }

    @GetMapping
    public String list(@AuthenticationPrincipal AppUser me, WorkFilter filter,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("works", service.search(me, filter, PageRequest.of(Math.max(page, 0), 15)));
        model.addAttribute("filter", filter);
        model.addAttribute("blocks", blocks.findAllByOrderByName());
        model.addAttribute("statuses", WorkStatus.values());
        return "works/list";
    }

    @GetMapping("/{id}")
    public String detail(@AuthenticationPrincipal AppUser me, @PathVariable Long id,
                         @RequestParam(defaultValue = "overview") String tab, Model model) {
        Work work = access.work(me, id);
        Tab current = TABS.stream().filter(t -> t.key().equals(tab)).findFirst().orElse(TABS.getFirst());
        List<Report> visible = reports.findByWorkIdOrderByEventDateDescIdDesc(id).stream()
                .filter(report -> access.canSee(me, report))
                .toList();

        model.addAttribute("work", work);
        model.addAttribute("tabs", TABS);
        model.addAttribute("tab", current);
        model.addAttribute("reports", current.type() == null ? visible
                : visible.stream().filter(report -> report.getType() == current.type()).toList());
        model.addAttribute("disputes", disputes.byReport(visible));
        model.addAttribute("updates", progress.findByWorkIdOrderByIdDesc(id));
        model.addAttribute("documents", reportService.evidenceOf(visible));
        model.addAttribute("allowedTypes", access.isEngineerOf(me, work)
                ? Arrays.stream(ReportType.values()).filter(type -> reportService.isAllowed(type, work)).toList()
                : List.of());
        model.addAttribute("canUpdateProgress", access.isEngineerOf(me, work) && !work.isFinished());
        return "works/detail";
    }

    @GetMapping("/new")
    public String add(@RequestParam(required = false) Long contractorId, Model model) {
        model.addAttribute("form", new WorkForm("", contractorId, null, null, null, null, null));
        return form(model, null);
    }

    @PostMapping("/new")
    public String create(@Valid @ModelAttribute("form") WorkForm form, BindingResult errors, Model model,
                         RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                Work work = service.create(form);
                flash.addFlashAttribute("success", "The work was added.");
                return "redirect:/works/" + work.getId();
            } catch (RuleException e) {
                errors.reject("rule", e.getMessage());
            }
        }
        return form(model, null);
    }

    @GetMapping("/{id}/edit")
    public String edit(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Work work = access.work(me, id);
        model.addAttribute("form", WorkForm.of(work));
        return form(model, work);
    }

    @PostMapping("/{id}/edit")
    public String update(@AuthenticationPrincipal AppUser me, @PathVariable Long id,
                         @Valid @ModelAttribute("form") WorkForm form, BindingResult errors, Model model,
                         RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                service.update(id, form);
                flash.addFlashAttribute("success", "The work was saved.");
                return "redirect:/works/" + id;
            } catch (RuleException e) {
                errors.reject("rule", e.getMessage());
            }
        }
        return form(model, access.work(me, id));
    }

    @GetMapping("/{id}/progress/new")
    public String progressForm(@AuthenticationPrincipal AppUser me, @PathVariable Long id, Model model) {
        Work work = access.workOfEngineer(me, id);
        model.addAttribute("work", work);
        model.addAttribute("percent", work.getProgressPercent());
        model.addAttribute("note", "");
        return "works/progress";
    }

    @PostMapping("/{id}/progress/new")
    public String updateProgress(@AuthenticationPrincipal AppUser me, @PathVariable Long id,
                                 @RequestParam int percent, @RequestParam String note, Model model,
                                 RedirectAttributes flash) {
        try {
            service.updateProgress(me, id, percent, note);
        } catch (RuleException e) {
            model.addAttribute("work", access.workOfEngineer(me, id));
            model.addAttribute("percent", percent);
            model.addAttribute("note", note);
            model.addAttribute("error", e.getMessage());
            return "works/progress";
        }
        flash.addFlashAttribute("success", "Progress was updated.");
        return "redirect:/works/" + id + "?tab=progress";
    }

    private String form(Model model, Work work) {
        model.addAttribute("work", work);
        model.addAttribute("contractors", contractors.findByActiveTrueOrderByName());
        model.addAttribute("blocks", blocks.findAllByOrderByName());
        model.addAttribute("engineers", users.findByRoleAndActiveTrueOrderByName(Role.FIELD_ENGINEER));
        return "works/form";
    }
}
