package org.drda.passport.scoring;

import java.math.BigDecimal;

import org.drda.passport.common.Labelled;

public enum Grade implements Labelled {

    EXCELLENT("Excellent", "status-success"),
    GOOD("Good", "status-success"),
    NEEDS_ATTENTION("Needs attention", "status-warning"),
    HIGH_CONCERN("High concern", "status-danger");

    private final String label;
    private final String style;

    Grade(String label, String style) {
        this.label = label;
        this.style = style;
    }

    /** Uses the rounded score, so the shown score and grade always agree. */
    public static Grade of(BigDecimal score, ScoringRules rules) {
        if (score.compareTo(rules.excellentFrom()) >= 0) {
            return EXCELLENT;
        }
        if (score.compareTo(rules.goodFrom()) >= 0) {
            return GOOD;
        }
        return score.compareTo(rules.attentionFrom()) >= 0 ? NEEDS_ATTENTION : HIGH_CONCERN;
    }

    @Override
    public String label() {
        return label;
    }

    public String style() {
        return style;
    }
}
