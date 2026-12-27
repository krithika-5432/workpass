package org.drda.passport.scoring.rule;

import java.math.BigDecimal;
import java.util.List;

import org.drda.passport.scoring.ScoreLine;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** A completed work keeps all 100. A work abandoned by the contractor loses all of it. */
@Component
@Order(3)
public class CompletionRule implements ScoreRule {

    @Override
    public String name() {
        return "Completion";
    }

    @Override
    public BigDecimal weight(ScoringRules rules) {
        return rules.completionWeight();
    }

    @Override
    public List<ScoreLine> deductions(WorkFacts work, ScoringRules rules) {
        return work.abandonedByContractor()
                ? List.of(new ScoreLine(work.endingRecordId(), "Abandoned by the contractor", HUNDRED))
                : List.of();
    }
}
