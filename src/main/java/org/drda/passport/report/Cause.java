package org.drda.passport.report;

import org.drda.passport.common.Labelled;

public enum Cause implements Labelled {

    CONTRACTOR("Contractor"),
    DEPARTMENT("Department"),
    NATURAL("Natural"),
    OTHER("Other");

    private final String label;

    Cause(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
