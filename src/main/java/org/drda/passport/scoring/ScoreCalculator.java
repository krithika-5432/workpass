package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.drda.passport.scoring.ContractorScore.LeftOut;
import org.drda.passport.scoring.rule.ScoreRule;
import org.springframework.stereotype.Component;

/**
 * Turns facts into a score. It uses no database and no clock, so the same facts
 * always give the same score and it is easy to test.
 */
@Component
public class ScoreCalculator {

    private final List<ScoreRule> parts;
    private final FlagService flags;

    /** Spring finds the five ScoreRule classes and passes them in, in @Order. */
    public ScoreCalculator(List<ScoreRule> parts, FlagService flags) {
        this.parts = parts;
        this.flags = flags;
    }

    public ContractorScore calculate(List<WorkFacts> works, ScoringRules rules, LocalDate asOf) {
        List<WorkScore> scored = new ArrayList<>();
        List<LeftOut> leftOut = new ArrayList<>();
        for (WorkFacts work : works) {
            String reason = reasonToLeaveOut(work);
            if (reason == null) {
                scored.add(scoreWork(work, rules, asOf));
            } else {
                leftOut.add(new LeftOut(work.workId(), work.title(), reason));
            }
        }

        BigDecimal score = null;
        Grade grade = null;
        if (scored.size() >= rules.minimumWorks()) {
            score = average(scored).setScale(1, RoundingMode.HALF_UP);
            grade = Grade.of(score, rules);
        }
        return new ContractorScore(score, grade, averageParts(scored, rules), scored, leftOut,
                flags.flags(works, rules, asOf), flags.strengths(works));
    }

    public WorkScore scoreWork(WorkFacts work, ScoringRules rules, LocalDate asOf) {
        List<PartScore> scores = parts.stream().map(part -> part.score(work, rules)).toList();
        BigDecimal total = scores.stream().map(PartScore::points).reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean capped = work.abandonedByContractor() && total.compareTo(rules.abandonedWorkCap()) > 0;
        return new WorkScore(work.workId(), work.title(), work.finishedOn(), scores,
                (capped ? rules.abandonedWorkCap() : total).setScale(2, RoundingMode.HALF_UP), capped,
                sizeFactor(work.contractValue(), rules), ageFactor(work.finishedOn(), rules, asOf));
    }

    private static String reasonToLeaveOut(WorkFacts work) {
        if (work.finishedOn() == null) {
            return "Still going on";
        }
        if (work.abandoned() && work.endingRecordId() == null) {
            return "The record that it was abandoned is under dispute";
        }
        if (work.abandoned()) {
            return work.contractorsFault() ? null : "Abandoned for reasons outside the contractor's control";
        }
        return work.inspected() ? null : "No verified inspection";
    }

    private static BigDecimal sizeFactor(BigDecimal value, ScoringRules rules) {
        if (value.compareTo(rules.mediumWorkFrom()) < 0) {
            return rules.smallWorkFactor();
        }
        return value.compareTo(rules.largeWorkAbove()) <= 0 ? rules.mediumWorkFactor() : rules.largeWorkFactor();
    }

    private static BigDecimal ageFactor(LocalDate finishedOn, ScoringRules rules, LocalDate asOf) {
        if (finishedOn.plusYears(rules.recentUnderYears()).isAfter(asOf)) {
            return rules.recentFactor();
        }
        return finishedOn.plusYears(rules.oldAboveYears()).isBefore(asOf) ? rules.oldFactor() : rules.middleFactor();
    }

    /** Large and recent works pull the average more than small and old ones. */
    private static BigDecimal average(List<WorkScore> works) {
        BigDecimal weighted = works.stream().map(WorkScore::weightedScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal weight = works.stream().map(WorkScore::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        return weighted.divide(weight, 6, RoundingMode.HALF_UP);
    }

    private List<PartScore> averageParts(List<WorkScore> works, ScoringRules rules) {
        List<PartScore> result = new ArrayList<>();
        if (works.isEmpty()) {
            return result;
        }
        BigDecimal weight = works.stream().map(WorkScore::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        for (int i = 0; i < parts.size(); i++) {
            int index = i;
            BigDecimal value = works.stream()
                    .map(work -> work.parts().get(index).value().multiply(work.weight()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(weight, 2, RoundingMode.HALF_UP);
            BigDecimal partWeight = parts.get(i).weight(rules);
            BigDecimal points = value.multiply(partWeight).divide(ScoreRule.HUNDRED, 2, RoundingMode.HALF_UP);
            result.add(new PartScore(parts.get(i).name(), value, partWeight, points, List.of()));
        }
        return result;
    }
}
