package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.util.List;

/** One of the five parts: its value out of 100, its weight, and the points it adds. */
public record PartScore(String name, BigDecimal value, BigDecimal weight, BigDecimal points,
                        List<ScoreLine> lines) {
}
