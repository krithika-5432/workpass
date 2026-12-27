package org.drda.passport.user;

import jakarta.validation.Valid;

import org.drda.passport.common.RuleException;
import org.drda.passport.contractor.ContractorRepository;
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
@RequestMapping("/admin/users")
public class UserController {

    private final UserRepository users;
    private final UserService service;
    private final ContractorRepository contractors;

    public UserController(UserRepository users, UserService service, ContractorRepository contractors) {
        this.users = users;
        this.service = service;
        this.contractors = contractors;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Role role,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("users", users.search(q.trim(), role, PageRequest.of(Math.max(page, 0), 20)));
        model.addAttribute("roles", Role.values());
        return "users/list";
    }

    @GetMapping("/new")
    public String add(Model model) {
        model.addAttribute("form", new UserForm("", "", null, null, ""));
        return form(model, null);
    }

    @PostMapping("/new")
    public String create(@Valid @ModelAttribute("form") UserForm form, BindingResult errors, Model model,
                         RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                User user = service.create(form);
                flash.addFlashAttribute("success", user.getName() + " was added. "
                        + "Give them the temporary password in person.");
                return "redirect:/admin/users";
            } catch (RuleException e) {
                errors.reject("rule", e.getMessage());
            }
        }
        return form(model, null);
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        User user = service.get(id);
        Long contractorId = user.getContractor() == null ? null : user.getContractor().getId();
        model.addAttribute("form",
                new UserForm(user.getName(), user.getEmail(), user.getRole(), contractorId, ""));
        return form(model, user);
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") UserForm form,
                         BindingResult errors, Model model, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                service.update(id, form);
                flash.addFlashAttribute("success", "The user was saved.");
                return "redirect:/admin/users";
            } catch (RuleException e) {
                errors.reject("rule", e.getMessage());
            }
        }
        return form(model, service.get(id));
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable Long id, @RequestParam boolean active,
                            @AuthenticationPrincipal AppUser me, RedirectAttributes flash) {
        service.setActive(id, active, me);
        flash.addFlashAttribute("success", active ? "The account is active." : "The account was deactivated.");
        return "redirect:/admin/users/" + id + "/edit";
    }

    @PostMapping("/{id}/password")
    public String resetPassword(@PathVariable Long id, @RequestParam String temporaryPassword,
                                RedirectAttributes flash) {
        service.resetPassword(id, temporaryPassword);
        flash.addFlashAttribute("success", "The temporary password was set. "
                + "The user must change it at the next sign-in.");
        return "redirect:/admin/users/" + id + "/edit";
    }

    private String form(Model model, User user) {
        model.addAttribute("user", user);
        model.addAttribute("roles", Role.values());
        model.addAttribute("contractors", contractors.findAllByOrderByName());
        return "users/form";
    }
}
