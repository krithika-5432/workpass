package org.drda.passport.scoring;

import java.math.BigDecimal;

/** One reason why a part lost points, and the record that proves it. */
public record ScoreLine(Long recordId, String text, BigDecimal deduction) {
}
