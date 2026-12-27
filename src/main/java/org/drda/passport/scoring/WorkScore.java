package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** The score of one finished work. "capped" means the limit for abandoned works was used. */
public record WorkScore(Long workId, String title, LocalDate finishedOn, List<PartScore> parts, BigDecimal score,
                        boolean capped, BigDecimal sizeFactor, BigDecimal ageFactor) {

    public BigDecimal weight() {
        return sizeFactor.multiply(ageFactor);
    }

    public BigDecimal weightedScore() {
        return score.multiply(weight());
    }
}
