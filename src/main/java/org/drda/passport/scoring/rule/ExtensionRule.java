package org.drda.passport.scoring.rule;

import java.math.BigDecimal;
import java.util.List;

import org.drda.passport.scoring.ScoreLine;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Takes away the same amount for each extension the contractor caused. */
@Component
@Order(4)
public class ExtensionRule implements ScoreRule {

    @Override
    public String name() {
        return "Extensions";
    }

    @Override
    public BigDecimal weight(ScoringRules rules) {
        return rules.extensionWeight();
    }

    @Override
    public List<ScoreLine> deductions(WorkFacts work, ScoringRules rules) {
        return work.extensions().stream()
                .map(extension -> new ScoreLine(extension.recordId(),
                        "Extension of " + extension.extraDays() + " days: " + extension.reason(),
                        rules.extensionDeduction()))
                .toList();
    }
}
