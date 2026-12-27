package org.drda.passport.risk;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.drda.passport.report.DefectCategory;
import org.drda.passport.report.Severity;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.TestRules;
import org.drda.passport.scoring.WorkFacts;
import org.junit.jupiter.api.Test;

/** Tests the patterns alone, without a database. */
class RiskFinderTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 1);

    private final ScoringRules rules = TestRules.firstVersion();
    private final RiskFinder finder = new RiskFinder();

    @Test
    void aCleanRecordGivesNoAlerts() {
        assertThat(find(List.of(work(1, List.of(), List.of(), true)))).isEmpty();
    }

    @Test
    void delaysAreAPatternOnlyWhenTheyAreRepeatedAndRecent() {
        assertThat(kinds(List.of(work(1, List.of(delay(1, TODAY)), List.of(), true)))).isEmpty();
        assertThat(kinds(List.of(work(1, List.of(delay(1, TODAY), delay(2, TODAY)), List.of(), true))))
                .containsExactly(AlertKind.REPEATED_DELAYS);
        LocalDate longAgo = TODAY.minusYears(5);
        assertThat(kinds(List.of(work(1, List.of(delay(1, longAgo), delay(2, longAgo)), List.of(),
                true)))).isEmpty();
    }

    @Test
    void theSameDefectMustBeInDifferentWorks() {
        List<WorkFacts.DefectFound> twice = List.of(defect(1), defect(2));
        assertThat(kinds(List.of(work(1, List.of(), twice, true)))).isEmpty();
        assertThat(kinds(List.of(work(1, List.of(), List.of(defect(1)), true),
                work(2, List.of(), List.of(defect(2)), true), work(3, List.of(), List.of(defect(3)), true))))
                .containsExactly(AlertKind.REPEATED_DEFECT);
    }

    @Test
    void aCompletedWorkWithoutAnInspectionIsPointedOut() {
        assertThat(kinds(List.of(work(1, List.of(), List.of(), false)))).containsExactly(AlertKind.NOT_INSPECTED);
    }

    @Test
    void aWorkIsBehindPlanWhenTimeRunsFarAheadOfProgress() {
        LocalDate start = TODAY.minusDays(50);
        LocalDate due = TODAY.plusDays(50);
        assertThat(finder.find(List.of(), List.of(new RiskFinder.Ongoing(1L, "Road", start, due, 21)), List.of(),
                rules, TODAY)).isEmpty();
        assertThat(finder.find(List.of(), List.of(new RiskFinder.Ongoing(1L, "Road", start, due, 20)), List.of(),
                rules, TODAY)).singleElement().extracting(RiskAlert::sentence).asString().startsWith("50% of the time");
    }

    @Test
    void aNewRecordChangesTheKeySoAReviewedAlertOpensAgain() {
        RiskAlert two = sameFile(Map.of(1L, "First", 2L, "Second"));
        RiskAlert three = sameFile(Map.of(1L, "First", 2L, "Second", 3L, "Third"));
        assertThat(two.key()).isNotEqualTo(three.key());
        assertThat(two.key()).isEqualTo(sameFile(Map.of(2L, "Second", 1L, "First")).key());
    }

    private RiskAlert sameFile(Map<Long, String> records) {
        return finder.find(List.of(), List.of(), List.of(new RiskFinder.SameFile("a.png", records)), rules, TODAY)
                .getFirst();
    }

    private List<RiskAlert> find(List<WorkFacts> works) {
        return finder.find(works, List.of(), List.of(), rules, TODAY);
    }

    private List<AlertKind> kinds(List<WorkFacts> works) {
        return find(works).stream().map(RiskAlert::kind).toList();
    }

    private static WorkFacts work(long id, List<WorkFacts.Delay> delays, List<WorkFacts.DefectFound> defects,
                                  boolean inspected) {
        return new WorkFacts(id, "Work " + id, new BigDecimal("100000"), 100, TODAY, false, false, inspected, 9L,
                delays, defects, List.of(), List.of());
    }

    private static WorkFacts.Delay delay(long record, LocalDate date) {
        return new WorkFacts.Delay(record, date, 10, "Labour");
    }

    private static WorkFacts.DefectFound defect(long record) {
        return new WorkFacts.DefectFound(record, DefectCategory.values()[0], Severity.MAJOR, true);
    }
}
