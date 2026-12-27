package org.drda.passport.scoring.rule;

import java.math.BigDecimal;
import java.util.List;

import org.drda.passport.report.Severity;
import org.drda.passport.scoring.ScoreLine;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Takes away points for each defect, and gives part of them back if it was fixed on time. */
@Component
@Order(2)
public class QualityRule implements ScoreRule {

    @Override
    public String name() {
        return "Quality";
    }

    @Override
    public BigDecimal weight(ScoringRules rules) {
        return rules.qualityWeight();
    }

    @Override
    public List<ScoreLine> deductions(WorkFacts work, ScoringRules rules) {
        return work.defects().stream()
                .map(defect -> {
                    BigDecimal full = deductionFor(defect.severity(), rules);
                    BigDecimal kept = defect.fixedOnTime()
                            ? full.multiply(BigDecimal.ONE.subtract(rules.fixedRefund())) : full;
                    String text = defect.severity().label() + " defect, " + defect.category().label().toLowerCase()
                            + (defect.fixedOnTime() ? ", fixed on time" : ", not fixed on time");
                    return new ScoreLine(defect.recordId(), text, kept);
                })
                .toList();
    }

    private static BigDecimal deductionFor(Severity severity, ScoringRules rules) {
        return switch (severity) {
            case MINOR -> rules.minorDeduction();
            case MAJOR -> rules.majorDeduction();
            case CRITICAL -> rules.criticalDeduction();
        };
    }
}
