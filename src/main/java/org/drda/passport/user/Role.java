package org.drda.passport.user;

import org.drda.passport.common.Labelled;

public enum Role implements Labelled {

    ADMIN("Admin"),
    FIELD_ENGINEER("Field engineer"),
    REVIEWING_OFFICER("Reviewing officer"),
    DECISION_OFFICER("Decision officer"),
    CONTRACTOR("Contractor");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    @Override
    public String label() {
        return label;
    }
}
