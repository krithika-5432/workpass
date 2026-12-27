package org.drda.passport.risk;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.drda.passport.report.DefectCategory;
import org.drda.passport.report.Severity;
import org.drda.passport.risk.RiskAlert.Source;
import org.drda.passport.scoring.ScoringRules;
import org.drda.passport.scoring.WorkFacts;
import org.springframework.stereotype.Component;

/**
 * Looks for patterns in the records of one contractor. Like ScoreCalculator it
 * uses no database and no clock. The facts hold only verified problems that the
 * contractor caused and that are not under dispute.
 */
@Component
public class RiskFinder {

    static final int EXTENSIONS_ON_ONE_WORK = 2;
    /** Percent of the time used, minus percent of the work done. */
    static final int BEHIND_BY = 30;

    /** A work that is still going on. */
    public record Ongoing(Long workId, String title, LocalDate start, LocalDate due, int progress) {
    }

    /** Records that carry exactly the same file. */
    public record SameFile(String fileName, Map<Long, String> records) {
    }

    public List<RiskAlert> find(List<WorkFacts> works, List<Ongoing> ongoing, List<SameFile> sameFiles,
                                ScoringRules rules, LocalDate today) {
        List<RiskAlert> alerts = new ArrayList<>();
        works.stream().filter(WorkFacts::abandonedByContractor).forEach(work -> alerts.add(RiskAlert.of(
                AlertKind.ABANDONED, work.workId(), "Abandoned through the contractor's fault: " + work.title() + ".",
                List.of(Source.record(work.endingRecordId(), "Abandonment record")))));
        repeatedDelays(works, rules, today, alerts);
        repeatedDefects(works, rules, alerts);
        for (WorkFacts work : works) {
            lookAtOneWork(work, alerts);
        }
        ongoing.forEach(work -> behindPlan(work, today, alerts));
        sameFiles.forEach(file -> alerts.add(RiskAlert.of(AlertKind.REUSED_FILE,
                file.records().keySet().stream().max(Comparator.naturalOrder()).orElseThrow(),
                "The file " + file.fileName() + " is attached to " + file.records().size()
                        + " different records. Ask the field engineer why.",
                file.records().entrySet().stream().map(record -> Source.record(record.getKey(), record.getValue()))
                        .toList())));
        alerts.sort(Comparator.comparing((RiskAlert alert) -> !alert.kind().urgent())
                .thenComparing(RiskAlert::kind));
        return alerts;
    }

    private static void repeatedDelays(List<WorkFacts> works, ScoringRules rules, LocalDate today,
                                       List<RiskAlert> alerts) {
        LocalDate since = today.minusMonths(rules.delayFlagMonths());
        List<Source> sources = new ArrayList<>();
        int days = 0;
        for (WorkFacts work : works) {
            for (WorkFacts.Delay delay : work.delays()) {
                if (!delay.date().isBefore(since)) {
                    sources.add(Source.record(delay.recordId(), work.title() + ", " + delay.days() + " days"));
                    days += delay.days();
                }
            }
        }
        if (sources.size() >= rules.delayFlagCount()) {
            alerts.add(RiskAlert.of(AlertKind.REPEATED_DELAYS, "all", "Caused " + sources.size()
                    + " delays, " + days + " days in total, in the last " + rules.delayFlagMonths() + " months.",
                    sources));
        }
    }

    private static void repeatedDefects(List<WorkFacts> works, ScoringRules rules, List<RiskAlert> alerts) {
        Map<DefectCategory, Map<Long, Source>> found = new TreeMap<>();
        for (WorkFacts work : works) {
            for (WorkFacts.DefectFound defect : work.defects()) {
                found.computeIfAbsent(defect.category(), category -> new TreeMap<>())
                        .putIfAbsent(work.workId(), Source.record(defect.recordId(), work.title()));
            }
        }
        found.forEach((category, byWork) -> {
            if (byWork.size() >= rules.defectFlagWorks()) {
                alerts.add(RiskAlert.of(AlertKind.REPEATED_DEFECT, category, category.label()
                        + " defects were found in " + byWork.size() + " different works.",
                        List.copyOf(byWork.values())));
            }
        });
    }

    private static void lookAtOneWork(WorkFacts work, List<RiskAlert> alerts) {
        List<Source> notFixed = work.defects().stream()
                .filter(defect -> defect.severity() != Severity.MINOR && !defect.fixedOnTime())
                .collect(Collectors.toMap(WorkFacts.DefectFound::recordId,
                        defect -> Source.record(defect.recordId(), "Inspection record"),
                        (first, second) -> first, TreeMap::new))
                .values().stream().toList();
        long defects = work.defects().stream()
                .filter(defect -> defect.severity() != Severity.MINOR && !defect.fixedOnTime()).count();
        if (defects > 0) {
            alerts.add(RiskAlert.of(AlertKind.DEFECT_NOT_FIXED, work.workId() + "/" + defects,
                    defects + (defects == 1 ? " serious defect was" : " serious defects were")
                            + " not fixed on time: " + work.title() + ".", notFixed));
        }
        if (work.extensions().size() >= EXTENSIONS_ON_ONE_WORK) {
            alerts.add(RiskAlert.of(AlertKind.REPEATED_EXTENSIONS, work.workId(), work.extensions().size()
                    + " extensions were needed because of the contractor: " + work.title() + ".",
                    work.extensions().stream().map(extension -> Source.record(extension.recordId(),
                            extension.extraDays() + " days, " + extension.reason().toLowerCase())).toList()));
        }
        if (work.finishedOn() != null && !work.abandoned() && !work.inspected()) {
            alerts.add(RiskAlert.of(AlertKind.NOT_INSPECTED, work.workId(),
                    "Completed, but no inspection was verified: " + work.title() + ".",
                    List.of(Source.work(work.workId(), work.title()))));
        }
    }

    private static void behindPlan(Ongoing work, LocalDate today, List<RiskAlert> alerts) {
        long planned = Math.max(1, ChronoUnit.DAYS.between(work.start(), work.due()));
        long used = ChronoUnit.DAYS.between(work.start(), today);
        long timeUsed = Math.clamp(used * 100 / planned, 0, 100);
        if (timeUsed - work.progress() >= BEHIND_BY) {
            alerts.add(RiskAlert.of(AlertKind.BEHIND_PLAN, work.workId(), timeUsed + "% of the time is used, but only "
                    + work.progress() + "% of the work is done: " + work.title() + ".",
                    List.of(Source.work(work.workId(), work.title()))));
        }
    }
}
