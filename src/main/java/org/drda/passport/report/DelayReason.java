package org.drda.passport.report;

import org.drda.passport.common.Labelled;

public enum DelayReason implements Labelled {

    LABOUR("Labour shortage"),
    MATERIAL("Material shortage"),
    EQUIPMENT("Equipment problem"),
    FUNDS("Contractor funds"),
    LAND_OR_APPROVAL("Land or approval pending"),
    DESIGN_CHANGE("Design change"),
    PAYMENT("Late payment by department"),
    WEATHER("Rain or flood"),
    OTHER("Other");

    private final String label;

    DelayReason(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
