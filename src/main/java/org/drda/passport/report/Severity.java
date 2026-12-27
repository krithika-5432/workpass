package org.drda.passport.report;

import org.drda.passport.common.Labelled;

public enum Severity implements Labelled {

    MINOR("Minor"),
    MAJOR("Major"),
    CRITICAL("Critical");

    private final String label;

    Severity(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
