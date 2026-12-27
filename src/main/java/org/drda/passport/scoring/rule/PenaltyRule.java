package org.drda.passport.scoring.rule;

import java.math.BigDecimal;
import java.util.List;

import org.drda.passport.common.IndianFormat;
import org.drda.passport.scoring.ScoreLine;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Takes away ten times the penalty, as a percentage of the contract value. */
@Component
@Order(5)
public class PenaltyRule implements ScoreRule {

    @Override
    public String name() {
        return "Penalties";
    }

    @Override
    public BigDecimal weight(ScoringRules rules) {
        return rules.penaltyWeight();
    }

    @Override
    public List<ScoreLine> deductions(WorkFacts work, ScoringRules rules) {
        return work.penalties().stream()
                .map(penalty -> new ScoreLine(penalty.recordId(),
                        "Penalty of " + IndianFormat.rupees(penalty.amount()) + ": " + penalty.reason(),
                        ScoreRule.percent(penalty.amount(), work.contractValue())
                                .multiply(rules.penaltyMultiplier())))
                .toList();
    }
}
