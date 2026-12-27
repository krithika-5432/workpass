package org.drda.passport.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.drda.passport.user.AppUser;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Compares the session with the database on every page. An account that was
 * deactivated, or whose role or password changed, is signed out at once.
 */
@Component
class AccountCheck implements HandlerInterceptor {

    private final UserRepository users;

    AccountCheck(UserRepository users) {
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AppUser me)) {
            return true;
        }
        User user = users.findById(me.id()).orElse(null);
        if (user == null || !user.isActive() || user.getRole() != me.role()
                || !user.getPasswordHash().equals(me.passwordHash())) {
            request.logout();
            response.sendRedirect("/login?ended");
            return false;
        }
        if (user.isMustChangePassword() && !request.getRequestURI().startsWith("/profile")) {
            response.sendRedirect("/profile?change");
            return false;
        }
        return true;
    }
}
