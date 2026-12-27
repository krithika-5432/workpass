package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.util.List;

/**
 * The full result for one contractor. It is saved with the score, so an old
 * score can still be explained after the rules or records change.
 */
public record ContractorScore(BigDecimal score, Grade grade, List<PartScore> parts, List<WorkScore> works,
                              List<LeftOut> leftOut, Flags flags, List<String> strengths) {

    public record LeftOut(Long workId, String title, String reason) {
    }

    public record Flags(boolean abandonment, boolean delays, boolean defects, List<String> sentences) {
    }

    public WorkScore ofWork(Long workId) {
        return works.stream().filter(work -> work.workId().equals(workId)).findFirst().orElse(null);
    }

    /**
     * How much the limit for abandoned works lowers the total. The five parts
     * alone do not show this, so the passport prints it on its own line.
     */
    public BigDecimal lostToAbandonedLimit() {
        if (score == null || works.stream().noneMatch(WorkScore::capped)) {
            return BigDecimal.ZERO;
        }
        return parts.stream().map(PartScore::points).reduce(BigDecimal.ZERO, BigDecimal::add).subtract(score);
    }

    public BigDecimal totalWeight() {
        return works.stream().map(WorkScore::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalWeightedScore() {
        return works.stream().map(WorkScore::weightedScore).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
