package org.drda.passport.risk;

import org.drda.passport.common.Labelled;

/** The patterns the website looks for. "urgent" ones are listed first. */
public enum AlertKind implements Labelled {
    ABANDONED("Abandoned work", "alert-triangle", true),
    REPEATED_DELAYS("Repeated delays", "clock-exclamation", true),
    REPEATED_DEFECT("Same defect in several works", "wall", true),
    DEFECT_NOT_FIXED("Serious defects not fixed on time", "hammer", false),
    REPEATED_EXTENSIONS("Several extensions on one work", "calendar-plus", false),
    BEHIND_PLAN("Work is behind plan", "hourglass", false),
    NOT_INSPECTED("Finished without an inspection", "clipboard-check", true),
    REUSED_FILE("Same file used in several records", "copy", true);

    private final String label;
    private final String icon;
    private final boolean urgent;

    AlertKind(String label, String icon, boolean urgent) {
        this.label = label;
        this.icon = icon;
        this.urgent = urgent;
    }

    @Override
    public String label() {
        return label;
    }

    public String icon() {
        return icon;
    }

    public boolean urgent() {
        return urgent;
    }

    public String level() {
        return urgent ? "Check now" : "Watch";
    }

    public String style() {
        return urgent ? "status-danger" : "status-warning";
    }
}
