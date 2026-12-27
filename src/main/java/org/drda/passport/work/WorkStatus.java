package org.drda.passport.work;

import org.drda.passport.common.Labelled;

public enum WorkStatus implements Labelled {

    AWARDED("Awarded"),
    IN_PROGRESS("In progress"),
    COMPLETED("Completed"),
    ABANDONED("Abandoned");

    private final String label;

    WorkStatus(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }

    /** The CSS class for the word. */
    public String style() {
        return switch (this) {
            case AWARDED, IN_PROGRESS -> "status-neutral";
            case COMPLETED -> "status-success";
            case ABANDONED -> "status-danger";
        };
    }
}
