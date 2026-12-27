package org.drda.passport.config;

import java.net.URI;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.drda.passport.common.RuleException;
import org.drda.passport.notification.NotificationRepository;
import org.drda.passport.user.AppUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Things every page needs, and one place that turns known errors into messages. */
@ControllerAdvice
class PageAdvice {

    private static final Logger log = LoggerFactory.getLogger(PageAdvice.class);

    private final NotificationRepository notifications;

    PageAdvice(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @ModelAttribute("me")
    AppUser me(@AuthenticationPrincipal AppUser me) {
        return me;
    }

    @ModelAttribute("menu")
    List<Menu> menu(@AuthenticationPrincipal AppUser me) {
        return me == null ? List.of() : Menu.of(me);
    }

    @ModelAttribute("unread")
    long unread(@AuthenticationPrincipal AppUser me) {
        return me == null ? 0 : notifications.countByUserIdAndReadAtIsNull(me.id());
    }

    @ModelAttribute("path")
    String path(HttpServletRequest request) {
        return request.getRequestURI();
    }

    @ExceptionHandler(RuleException.class)
    String notAllowed(RuleException e, HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("error", e.getMessage());
        return "redirect:" + previousPage(request);
    }

    /** Two people saved the same record at the same moment. The first save won. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    String savedByAnother(ObjectOptimisticLockingFailureException e, HttpServletRequest request,
                          RedirectAttributes flash) {
        log.info("Two people changed the same record: {}", request.getRequestURI());
        flash.addFlashAttribute("error", request.getRequestURI().startsWith("/verification")
                ? RuleException.ALREADY_DECIDED
                : "Someone else changed this record first. Check it and try again.");
        return "redirect:" + previousPage(request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    String tooLarge(HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("error", "The files are too large. Each file can be up to 5 MB.");
        return "redirect:" + previousPage(request);
    }

    // Only the path is used, so this can never send someone to another website.
    private static String previousPage(HttpServletRequest request) {
        try {
            URI referer = URI.create(request.getHeader(HttpHeaders.REFERER));
            String path = referer.getRawPath();
            if (path != null && path.startsWith("/") && !path.startsWith("//")) {
                return referer.getRawQuery() == null ? path : path + "?" + referer.getRawQuery();
            }
        } catch (IllegalArgumentException | NullPointerException e) {
            log.debug("No usable previous page");
        }
        return "/dashboard";
    }
}
