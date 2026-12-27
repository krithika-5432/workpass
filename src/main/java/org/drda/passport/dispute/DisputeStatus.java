package org.drda.passport.dispute;

import org.drda.passport.common.Labelled;

public enum DisputeStatus implements Labelled {

    OPEN("Open"),
    UNDER_REVIEW("Under review"),
    ACCEPTED("Accepted"),
    REJECTED("Rejected");

    private final String label;

    DisputeStatus(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }

    /** The CSS class for the word. */
    public String style() {
        return switch (this) {
            case OPEN, UNDER_REVIEW -> "status-warning";
            case ACCEPTED -> "status-success";
            case REJECTED -> "status-neutral";
        };
    }

    public boolean isDecided() {
        return this == ACCEPTED || this == REJECTED;
    }
}
