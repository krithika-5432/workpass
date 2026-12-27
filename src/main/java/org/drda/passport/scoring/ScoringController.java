package org.drda.passport.scoring;

import java.util.List;

import jakarta.validation.Valid;

import org.drda.passport.user.AppUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/scoring")
public class ScoringController {

    /** The form is drawn from this list, so 30 fields do not need 30 copies of the same HTML. */
    public record Group(String title, List<Field> fields) {
    }

    public record Field(String name, String label) {
    }

    private static final List<Group> GROUPS = List.of(
            new Group("Weights, in percent", List.of(
                    new Field("timeWeight", "Time"),
                    new Field("qualityWeight", "Quality"),
                    new Field("completionWeight", "Completion"),
                    new Field("extensionWeight", "Extensions"),
                    new Field("penaltyWeight", "Penalties"))),
            new Group("Points taken away", List.of(
                    new Field("delayMultiplier", "For each 1% of delay"),
                    new Field("minorDeduction", "Minor defect"),
                    new Field("majorDeduction", "Major defect"),
                    new Field("criticalDeduction", "Critical defect"),
                    new Field("fixedRefund", "Share given back if fixed on time (0 to 1)"),
                    new Field("extensionDeduction", "Contractor-caused extension"),
                    new Field("penaltyMultiplier", "For each 1% of penalty"),
                    new Field("abandonedWorkCap", "Highest score of an abandoned work"))),
            new Group("Work size", List.of(
                    new Field("mediumWorkFrom", "Medium work from, in Rs"),
                    new Field("largeWorkAbove", "Large work above, in Rs"),
                    new Field("smallWorkFactor", "Small work counts x"),
                    new Field("mediumWorkFactor", "Medium work counts x"),
                    new Field("largeWorkFactor", "Large work counts x"))),
            new Group("Work age", List.of(
                    new Field("recentUnderYears", "Recent if under, in years"),
                    new Field("oldAboveYears", "Old if above, in years"),
                    new Field("recentFactor", "Recent work counts x"),
                    new Field("middleFactor", "Work in between counts x"),
                    new Field("oldFactor", "Old work counts x"))),
            new Group("Grades and flags", List.of(
                    new Field("minimumWorks", "Fewest works needed for a score"),
                    new Field("excellentFrom", "Excellent from"),
                    new Field("goodFrom", "Good from"),
                    new Field("attentionFrom", "Needs attention from"),
                    new Field("delayFlagCount", "Delays needed for a flag"),
                    new Field("delayFlagMonths", "Delay flag looks back, in months"),
                    new Field("defectFlagWorks", "Works with the same defect needed for a flag"))));

    private final ScoringVersionRepository versions;
    private final ScoringVersionService service;
    private final RecalculationService recalculation;

    public ScoringController(ScoringVersionRepository versions, ScoringVersionService service,
                             RecalculationService recalculation) {
        this.versions = versions;
        this.service = service;
        this.recalculation = recalculation;
    }

    @GetMapping
    public String list(Model model) {
        List<ScoringVersion> all = versions.findAllByOrderByVersionNumberDesc();
        model.addAttribute("versions", all);
        model.addAttribute("hasDraft", all.stream().anyMatch(v -> v.getStatus() == VersionStatus.DRAFT));
        return "scoring/list";
    }

    @PostMapping
    public String create(@AuthenticationPrincipal AppUser me) {
        return "redirect:/admin/scoring/" + service.createDraft(me).getId();
    }

    @GetMapping("/{id}")
    public String show(@PathVariable Long id, Model model) {
        ScoringVersion version = service.get(id);
        model.addAttribute("rules", version.getRules());
        return form(model, version);
    }

    @PostMapping("/{id}")
    public String save(@PathVariable Long id, @Valid @ModelAttribute("rules") ScoringRules rules,
                       BindingResult errors, Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return form(model, service.get(id));
        }
        service.update(id, rules);
        flash.addFlashAttribute("success", "The draft was saved. Preview its effect before publishing.");
        return "redirect:/admin/scoring/" + id;
    }

    @GetMapping("/{id}/preview")
    public String preview(@PathVariable Long id, Model model) {
        ScoringVersion version = service.get(id);
        model.addAttribute("version", version);
        model.addAttribute("rows", recalculation.previewAll(version.getRules()));
        return "scoring/preview";
    }

    @PostMapping("/{id}/publish")
    public String publish(@PathVariable Long id, RedirectAttributes flash) {
        service.publish(id);
        recalculation.recalculateAll();
        flash.addFlashAttribute("success", "The version was published and every score was recalculated.");
        return "redirect:/admin/scoring";
    }

    private String form(Model model, ScoringVersion version) {
        model.addAttribute("version", version);
        model.addAttribute("editable", version.getStatus() == VersionStatus.DRAFT);
        model.addAttribute("groups", GROUPS);
        return "scoring/form";
    }
}
