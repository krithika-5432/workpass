package org.drda.passport.scoring;

import org.drda.passport.common.Labelled;

public enum VersionStatus implements Labelled {

    DRAFT("Draft"),
    PUBLISHED("Current"),
    RETIRED("Old");

    private final String label;

    VersionStatus(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
