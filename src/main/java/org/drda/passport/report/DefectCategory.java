package org.drda.passport.report;

import org.drda.passport.common.Labelled;

public enum DefectCategory implements Labelled {

    MATERIALS("Materials"),
    WORKMANSHIP("Workmanship"),
    STRUCTURAL("Structural"),
    FINISHING("Finishing"),
    DRAINAGE("Drainage"),
    SAFETY("Safety"),
    OTHER("Other");

    private final String label;

    DefectCategory(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
