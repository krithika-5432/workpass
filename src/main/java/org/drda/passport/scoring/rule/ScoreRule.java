package org.drda.passport.scoring.rule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.drda.passport.scoring.PartScore;
import org.drda.passport.scoring.ScoreLine;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;

/**
 * One part of the score. Every part starts at 100 and loses points for each
 * problem. A class for a part only has to say what is taken away.
 */
public interface ScoreRule {

    BigDecimal HUNDRED = BigDecimal.valueOf(100);

    String name();

    BigDecimal weight(ScoringRules rules);

    List<ScoreLine> deductions(WorkFacts work, ScoringRules rules);

    default PartScore score(WorkFacts work, ScoringRules rules) {
        List<ScoreLine> lines = deductions(work, rules);
        BigDecimal lost = lines.stream().map(ScoreLine::deduction).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal value = HUNDRED.subtract(lost).max(BigDecimal.ZERO);
        BigDecimal points = value.multiply(weight(rules)).divide(HUNDRED, 4, RoundingMode.HALF_UP);
        return new PartScore(name(), value, weight(rules), points, lines);
    }

    /** What percentage "part" is of "whole". */
    static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return part.multiply(HUNDRED).divide(whole, 4, RoundingMode.HALF_UP);
    }
}
