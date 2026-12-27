package org.drda.passport.config;

import java.util.List;

import org.drda.passport.user.AppUser;

/**
 * One link of the menu, or a group with links inside. Hiding a link is not the
 * protection; SecurityConfig is.
 */
public record Menu(String label, String href, String icon, List<Menu> inside) {

    private static final Menu DASHBOARD = link("Dashboard", "/dashboard");
    private static final Menu CONTRACTORS = link("Contractors", "/contractors");
    private static final Menu WORKS = link("Works", "/works");
    private static final Menu DISPUTES = link("Disputes", "/disputes");
    private static final Menu ANALYSIS = group("Analysis",
            new Menu("Risk alerts", "/alerts", "alert-triangle", List.of()),
            new Menu("Block analytics", "/analytics", "map-2", List.of()),
            new Menu("Reports", "/summaries", "report-analytics", List.of()));
    private static final Menu MANAGE = group("Manage",
            new Menu("Scoring rules", "/admin/scoring", "scale", List.of()),
            new Menu("Users", "/admin/users", "users", List.of()),
            new Menu("Blocks", "/admin/blocks", "map-pin", List.of()),
            new Menu("Audit log", "/admin/audit", "history", List.of()));

    static List<Menu> of(AppUser me) {
        return switch (me.role()) {
            case ADMIN -> List.of(DASHBOARD, CONTRACTORS, WORKS, ANALYSIS, MANAGE);
            case FIELD_ENGINEER -> List.of(DASHBOARD, WORKS, link("My reports", "/reports"), DISPUTES);
            case REVIEWING_OFFICER -> List.of(DASHBOARD, link("Verification", "/verification"), DISPUTES, WORKS,
                    CONTRACTORS, ANALYSIS);
            case DECISION_OFFICER -> List.of(DASHBOARD, CONTRACTORS, link("Compare", "/contractors/compare"), WORKS,
                    ANALYSIS);
            case CONTRACTOR -> List.of(DASHBOARD, link("My passport", "/contractors/" + me.contractorId()), WORKS,
                    DISPUTES);
        };
    }

    public boolean isCurrent(String path) {
        if (!inside.isEmpty()) {
            return inside.stream().anyMatch(link -> link.isCurrent(path));
        }
        return path.equals(href) || path.startsWith(href + "/")
                && !(href.equals("/contractors") && path.equals("/contractors/compare"));
    }

    private static Menu link(String label, String href) {
        return new Menu(label, href, "", List.of());
    }

    private static Menu group(String label, Menu... links) {
        return new Menu(label, "", "", List.of(links));
    }
}
