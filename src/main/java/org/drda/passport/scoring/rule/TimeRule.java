package org.drda.passport.scoring.rule;

import java.math.BigDecimal;
import java.util.List;

import org.drda.passport.scoring.ScoreLine;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Takes away twice the delay, as a percentage of the original duration. */
@Component
@Order(1)
public class TimeRule implements ScoreRule {

    @Override
    public String name() {
        return "Time";
    }

    @Override
    public BigDecimal weight(ScoringRules rules) {
        return rules.timeWeight();
    }

    @Override
    public List<ScoreLine> deductions(WorkFacts work, ScoringRules rules) {
        BigDecimal originalDays = BigDecimal.valueOf(work.originalDays());
        return work.delays().stream()
                .map(delay -> {
                    BigDecimal percent = ScoreRule.percent(BigDecimal.valueOf(delay.days()), originalDays);
                    return new ScoreLine(delay.recordId(),
                            delay.days() + " days late out of " + work.originalDays() + " planned: " + delay.reason(),
                            percent.multiply(rules.delayMultiplier()));
                })
                .toList();
    }
}
