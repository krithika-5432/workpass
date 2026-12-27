package org.drda.passport.notification;

import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.user.AppUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationRepository notifications;

    public NotificationController(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public String list(@AuthenticationPrincipal AppUser me, @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("notifications",
                notifications.findByUserIdOrderByIdDesc(me.id(), PageRequest.of(Math.max(page, 0), 20)));
        return "notifications/list";
    }

    @PostMapping("/{id}/read")
    @Transactional
    public String markRead(@AuthenticationPrincipal AppUser me, @PathVariable Long id) {
        notifications.findByIdAndUserId(id, me.id()).orElseThrow(NotFoundException::new)
                .setReadAt(IndiaTime.now());
        return "redirect:/notifications";
    }

    @PostMapping("/read-all")
    @Transactional
    public String markAllRead(@AuthenticationPrincipal AppUser me) {
        notifications.markAllRead(me.id(), IndiaTime.now());
        return "redirect:/notifications";
    }
}
