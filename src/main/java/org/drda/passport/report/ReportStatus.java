package org.drda.passport.report;

import org.drda.passport.common.Labelled;

public enum ReportStatus implements Labelled {

    DRAFT("Draft"),
    SUBMITTED("Waiting for review"),
    VERIFIED("Verified"),
    RETURNED("Returned");

    private final String label;

    ReportStatus(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }

    /** The CSS class for the word. */
    public String style() {
        return switch (this) {
            case DRAFT -> "status-neutral";
            case SUBMITTED, RETURNED -> "status-warning";
            case VERIFIED -> "status-success";
        };
    }
}
