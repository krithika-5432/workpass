package org.drda.passport.report;

import org.drda.passport.common.Labelled;

public enum InspectionResult implements Labelled {

    SATISFACTORY("Satisfactory"),
    DEFECTS_FOUND("Defects found"),
    NOT_ACCEPTABLE("Not acceptable");

    private final String label;

    InspectionResult(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
