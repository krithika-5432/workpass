package org.drda.passport.report;

import org.drda.passport.common.Labelled;

public enum ReportType implements Labelled {

    INSPECTION("Inspection"),
    DELAY("Delay"),
    EXTENSION("Extension"),
    PENALTY("Penalty"),
    COMPLETION("Completion"),
    ABANDONMENT("Abandonment");

    private final String label;

    ReportType(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
