package org.drda.passport.scoring;

import java.math.BigDecimal;

/** The same numbers as migration V4, for tests that do not use a database. */
public final class TestRules {

    private TestRules() {
    }

    public static ScoringRules firstVersion() {
        return withWeights("30", "30", "20", "10", "10");
    }

    static ScoringRules withWeights(String time, String quality, String completion, String extension,
                                    String penalty) {
        return new ScoringRules(n(time), n(quality), n(completion), n(extension), n(penalty),
                n("2"), n("5"), n("15"), n("40"), n("0.5"), n("25"), n("10"), n("40"),
                n("1000000"), n("5000000"), n("1"), n("1.5"), n("2"), 2, 4, n("1"), n("0.7"), n("0.4"),
                3, n("85"), n("70"), n("50"), 2, 24, 2);
    }

    private static BigDecimal n(String value) {
        return new BigDecimal(value);
    }
}
