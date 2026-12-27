package org.drda.passport.user;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ProfileController {

    private final UserService users;

    public ProfileController(UserService users) {
        this.users = users;
    }

    @GetMapping("/profile")
    public String show(@AuthenticationPrincipal AppUser me, Model model) {
        model.addAttribute("user", users.get(me.id()));
        return "users/profile";
    }

    /** After the change every session of this user ends, so they sign in again. */
    @PostMapping("/profile/password")
    public String changePassword(@AuthenticationPrincipal AppUser me, @RequestParam String currentPassword,
                                 @RequestParam String newPassword, @RequestParam String repeatPassword,
                                 HttpServletRequest request) throws ServletException {
        users.changeOwnPassword(me, currentPassword, newPassword, repeatPassword);
        request.logout();
        return "redirect:/login?changed";
    }
}
