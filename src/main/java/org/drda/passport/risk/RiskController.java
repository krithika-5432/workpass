package org.drda.passport.risk;

import java.util.List;

import org.drda.passport.user.AppUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/alerts")
public class RiskController {

    private final RiskService service;

    public RiskController(RiskService service) {
        this.service = service;
    }

    @GetMapping
    public String list(@RequestParam(required = false) AlertKind kind,
                       @RequestParam(required = false) Long contractorId,
                       @RequestParam(defaultValue = "") String state, Model model) {
        List<RiskService.Listed> all = service.all();
        model.addAttribute("alerts", all.stream()
                .filter(listed -> kind == null || listed.alert().kind() == kind)
                .filter(listed -> contractorId == null || listed.contractor().getId().equals(contractorId))
                .filter(listed -> state.isEmpty() || state.equals("reviewed") == (listed.review() != null))
                .toList());
        model.addAttribute("contractors", all.stream().map(RiskService.Listed::contractor).distinct().toList());
        model.addAttribute("kinds", AlertKind.values());
        model.addAttribute("kind", kind);
        model.addAttribute("contractorId", contractorId);
        model.addAttribute("state", state);
        return "alerts/list";
    }

    @PostMapping("/review")
    public String review(@AuthenticationPrincipal AppUser me, @RequestParam Long contractorId,
                         @RequestParam String key, @RequestParam String note, RedirectAttributes flash) {
        service.review(me, contractorId, key, note);
        flash.addFlashAttribute("success", "Your review was saved. The score did not change.");
        return "redirect:/alerts?contractorId=" + contractorId;
    }
}
