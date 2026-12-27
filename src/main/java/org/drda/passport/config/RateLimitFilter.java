package org.drda.passport.config;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits how often one computer may sign in, upload or export in a minute.
 * The counts are kept in memory, which is enough for one running copy of the website.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_KEYS = 10_000;

    private record Count(long minute, int used) {
    }

    private final Map<String, Count> counts = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String kind = kindOf(request);
        if (kind != null && isOverLimit(kind + request.getRemoteAddr(), limitFor(kind))) {
            response.sendError(429);
            return;
        }
        chain.doFilter(request, response);
    }

    private static String kindOf(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean post = request.getMethod().equals("POST");
        String contentType = request.getContentType();
        if (post && path.equals("/login")) {
            return "login:";
        }
        if (post && contentType != null && contentType.startsWith("multipart/")) {
            return "upload:";
        }
        if (path.endsWith("/csv")) {
            return "export:";
        }
        return post && path.startsWith("/ai/") ? "ai:" : null;
    }

    private static int limitFor(String kind) {
        return kind.equals("upload:") ? 40 : 20;
    }

    private boolean isOverLimit(String key, int limit) {
        long minute = System.currentTimeMillis() / 60_000;
        if (counts.size() > MAX_KEYS) {
            counts.values().removeIf(count -> count.minute() != minute);
        }
        Count now = counts.compute(key, (k, old) ->
                old == null || old.minute() != minute ? new Count(minute, 1) : new Count(minute, old.used() + 1));
        return now.used() > limit;
    }
}
