package org.drda.passport.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.drda.passport.report.DefectCategory;
import org.drda.passport.report.Severity;
import org.drda.passport.scoring.WorkFacts.DefectFound;
import org.drda.passport.scoring.WorkFacts.Delay;
import org.drda.passport.scoring.WorkFacts.Extension;
import org.drda.passport.scoring.WorkFacts.Penalty;
import org.drda.passport.scoring.rule.CompletionRule;
import org.drda.passport.scoring.rule.ExtensionRule;
import org.drda.passport.scoring.rule.PenaltyRule;
import org.drda.passport.scoring.rule.QualityRule;
import org.drda.passport.scoring.rule.TimeRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tests the scoring formulas alone. No database and no web server is needed. */
class ScoreCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 1);
    private static final LocalDate RECENT = LocalDate.of(2026, 1, 1);

    private final ScoringRules rules = TestRules.firstVersion();
    private final ScoreCalculator calculator = new ScoreCalculator(
            List.of(new TimeRule(), new QualityRule(), new CompletionRule(), new ExtensionRule(), new PenaltyRule()),
            new FlagService());

    @Test
    void theExampleFromTheBriefScores83() {
        WorkFacts work = work(1).delay(30).defect(Severity.MAJOR, false).extension().penalty("20000").build();

        WorkScore score = calculator.scoreWork(work, rules, TODAY);

        assertThat(score.parts()).extracting(part -> part.value().intValue()).containsExactly(70, 85, 100, 75, 90);
        assertThat(score.score()).isEqualByComparingTo("83");
    }

    @Test
    void aWorkWithNoProblemsScores100() {
        assertThat(score(work(1))).isEqualByComparingTo("100");
    }

    @Test
    void noPartGoesBelowZero() {
        Facts terrible = work(1).delay(500).penalty("2000000").extension().extension().extension().extension().extension()
                .defect(Severity.CRITICAL, false).defect(Severity.CRITICAL, false).defect(Severity.CRITICAL, false);

        WorkScore result = calculator.scoreWork(terrible.build(), rules, TODAY);

        assertThat(result.parts()).allSatisfy(part -> assertThat(part.value()).isNotNegative());
        assertThat(result.score()).isEqualByComparingTo("20");
    }

    @ParameterizedTest
    @CsvSource({"MINOR, 95, 97.5", "MAJOR, 85, 92.5", "CRITICAL, 60, 80"})
    void halfThePointsComeBackWhenADefectIsFixedOnTime(Severity severity, String notFixed, String fixed) {
        assertThat(quality(work(1).defect(severity, false))).isEqualByComparingTo(notFixed);
        assertThat(quality(work(1).defect(severity, true))).isEqualByComparingTo(fixed);
    }

    @Test
    void aWorkAbandonedByTheContractorScoresAtMost40() {
        WorkScore score = calculator.scoreWork(work(1).abandoned(true).build(), rules, TODAY);

        assertThat(score.score()).isEqualByComparingTo("40");
        assertThat(score.capped()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"999999.99, 1", "1000000, 1.5", "5000000, 1.5", "5000000.01, 2"})
    void sizeDecidesHowMuchAWorkCounts(String value, String expected) {
        assertThat(calculator.scoreWork(work(1).value(value).build(), rules, TODAY).sizeFactor())
                .isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"2024-06-02, 1", "2024-06-01, 0.7", "2022-06-01, 0.7", "2022-05-31, 0.4"})
    void oldWorksCountLess(LocalDate finished, String expected) {
        assertThat(calculator.scoreWork(work(1).finished(finished).build(), rules, TODAY).ageFactor())
                .isEqualByComparingTo(expected);
    }

    @Test
    void largeAndRecentWorksPullTheAverageMore() {
        // Weights: 100 x 2 x 1, 100 x 1 x 0.4 and 40 x 1.5 x 1. Total 300 over 3.9.
        ContractorScore result = calculate(work(1).value("6000000"),
                work(2).value("500000").finished(LocalDate.of(2020, 1, 1)), work(3).abandoned(true));

        assertThat(result.score()).isEqualByComparingTo("76.9");
    }

    @Test
    void theLimitForAbandonedWorksIsShownSoThePartsAddUp() {
        ContractorScore result = calculate(work(1), work(2), work(3).abandoned(true));

        // The third work has 80 points from its parts, but may score only 40.
        assertThat(result.lostToAbandonedLimit().doubleValue()).isBetween(13.2, 13.5);
        assertThat(calculate(work(1), work(2), work(3)).lostToAbandonedLimit()).isZero();
    }

    @Test
    void fewerThanThreeWorksGiveNoScore() {
        ContractorScore result = calculate(work(1), work(2));

        assertThat(result.score()).isNull();
        assertThat(result.grade()).isNull();
        assertThat(result.works()).hasSize(2);
    }

    @Test
    void worksThatCannotBeJudgedAreLeftOutWithAReason() {
        ContractorScore result = calculate(work(1).finished(null), work(2).notInspected(), work(3).abandoned(false));

        assertThat(result.works()).isEmpty();
        assertThat(result.leftOut()).extracting(ContractorScore.LeftOut::reason).containsExactly("Still going on",
                "No verified inspection", "Abandoned for reasons outside the contractor's control");
    }

    @ParameterizedTest
    @CsvSource({"85, EXCELLENT", "84.9, GOOD", "70, GOOD", "69.9, NEEDS_ATTENTION", "50, NEEDS_ATTENTION",
            "49.9, HIGH_CONCERN"})
    void gradesStartExactlyAtTheirLimits(BigDecimal score, Grade expected) {
        assertThat(Grade.of(score, rules)).isEqualTo(expected);
    }

    @Test
    void flagsShowRepeatedProblems() {
        ContractorScore.Flags flags = calculate(work(1).delay(5).defect(Severity.MINOR, true),
                work(2).delay(5).defect(Severity.MINOR, true), work(3).abandoned(true)).flags();

        assertThat(flags.delays()).isTrue();
        assertThat(flags.defects()).isTrue();
        assertThat(flags.abandonment()).isTrue();
        assertThat(flags.sentences()).hasSize(3);
    }

    @Test
    void oneProblemOfEachKindGivesNoFlag() {
        ContractorScore.Flags flags = calculate(work(1).delay(5).defect(Severity.MAJOR, false), work(2)).flags();

        assertThat(flags.sentences()).isEmpty();
    }

    private BigDecimal score(Facts work) {
        return calculator.scoreWork(work.build(), rules, TODAY).score();
    }

    private BigDecimal quality(Facts work) {
        return calculator.scoreWork(work.build(), rules, TODAY).parts().get(1).value();
    }

    private ContractorScore calculate(Facts... works) {
        return calculator.calculate(List.of(works).stream().map(Facts::build).toList(), rules, TODAY);
    }

    private static Facts work(long id) {
        return new Facts(id);
    }

    /** Builds one work: Rs 20 lakh, 200 days, finished recently, inspected. Each test changes what it needs. */
    private static final class Facts {

        private final long id;
        private BigDecimal value = new BigDecimal("2000000");
        private LocalDate finished = RECENT;
        private boolean abandoned;
        private boolean contractorsFault;
        private boolean inspected = true;
        private final List<Delay> delays = new ArrayList<>();
        private final List<DefectFound> defects = new ArrayList<>();
        private final List<Extension> extensions = new ArrayList<>();
        private final List<Penalty> penalties = new ArrayList<>();

        private Facts(long id) {
            this.id = id;
        }

        private Facts value(String rupees) {
            value = new BigDecimal(rupees);
            return this;
        }

        private Facts finished(LocalDate date) {
            finished = date;
            return this;
        }

        private Facts abandoned(boolean byContractor) {
            abandoned = true;
            contractorsFault = byContractor;
            return this;
        }

        private Facts notInspected() {
            inspected = false;
            return this;
        }

        private Facts delay(int days) {
            delays.add(new Delay(1L, RECENT, days, "Labour shortage"));
            return this;
        }

        private Facts defect(Severity severity, boolean fixedOnTime) {
            defects.add(new DefectFound(2L, DefectCategory.MATERIALS, severity, fixedOnTime));
            return this;
        }

        private Facts extension() {
            extensions.add(new Extension(3L, 10, "Labour shortage"));
            return this;
        }

        private Facts penalty(String rupees) {
            penalties.add(new Penalty(4L, new BigDecimal(rupees), "Late"));
            return this;
        }

        private WorkFacts build() {
            return new WorkFacts(id, "Work " + id, value, 200, finished, abandoned, contractorsFault, inspected,
                    abandoned ? 5L : null, delays, defects, extensions, penalties);
        }
    }
}
