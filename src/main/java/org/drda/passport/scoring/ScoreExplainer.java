package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import org.drda.passport.scoring.rule.ScoreRule;

/**
 * Explains a score as "100 minus these lines". The lines always add up exactly
 * to the points that were lost, so an official can check the sum by hand.
 */
public final class ScoreExplainer {

    private ScoreExplainer() {
    }

    /** The largest loss is first. The list is empty when there is no score. */
    public static List<LostPoints> explain(ContractorScore result) {
        if (result.score() == null) {
            return List.of();
        }
        List<LostPoints> exact = new ArrayList<>();
        for (WorkScore work : result.works()) {
            BigDecimal share = work.weight().divide(result.totalWeight(), 12, RoundingMode.HALF_UP);
            BigDecimal total = BigDecimal.ZERO;
            for (PartScore part : work.parts()) {
                total = total.add(part.points());
                addLines(exact, work, part, share);
            }
            if (work.capped()) {
                exact.add(new LostPoints(work.workId(), work.title(), "Limit", "Limit for abandoned works", null,
                        total.subtract(work.score()).multiply(share)));
            }
        }
        return rounded(exact, ScoreRule.HUNDRED.subtract(result.score())).stream()
                .sorted(Comparator.comparing(LostPoints::points).reversed()).toList();
    }

    private static void addLines(List<LostPoints> exact, WorkScore work, PartScore part, BigDecimal share) {
        BigDecimal asked = part.lines().stream().map(ScoreLine::deduction).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (asked.signum() == 0) {
            return;
        }
        // A part cannot go below 0, so its lines share what was really lost.
        BigDecimal lost = ScoreRule.HUNDRED.subtract(part.value());
        for (ScoreLine line : part.lines()) {
            BigDecimal points = line.deduction().multiply(lost).divide(asked, 12, RoundingMode.HALF_UP)
                    .multiply(part.weight()).multiply(share).divide(ScoreRule.HUNDRED, 12, RoundingMode.HALF_UP);
            exact.add(new LostPoints(work.workId(), work.title(), part.name(), line.text(), line.recordId(), points));
        }
    }

    /**
     * Rounds every line down to 0.01, then gives the missing hundredths to the
     * lines that lost most by rounding. So the rounded lines still add up.
     */
    private static List<LostPoints> rounded(List<LostPoints> exact, BigDecimal target) {
        if (exact.isEmpty()) {
            return exact;
        }
        BigDecimal[] points = new BigDecimal[exact.size()];
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < points.length; i++) {
            points[i] = exact.get(i).points().setScale(2, RoundingMode.DOWN);
            sum = sum.add(points[i]);
        }
        int missing = target.subtract(sum).movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValue();
        List<Integer> order = IntStream.range(0, points.length).boxed()
                .sorted(Comparator.comparing((Integer i) -> exact.get(i).points().subtract(points[i])).reversed())
                .toList();
        BigDecimal step = new BigDecimal(missing < 0 ? "-0.01" : "0.01");
        for (int i = 0; i < Math.abs(missing); i++) {
            int line = order.get(i % points.length);
            points[line] = points[line].add(step);
        }
        return IntStream.range(0, points.length).mapToObj(i -> {
            LostPoints old = exact.get(i);
            return new LostPoints(old.workId(), old.work(), old.part(), old.text(), old.recordId(), points[i]);
        }).toList();
    }
}
