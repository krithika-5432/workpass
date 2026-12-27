package org.drda.passport.scoring;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.drda.passport.report.DefectCategory;
import org.springframework.stereotype.Component;

/** Finds repeated problems, and good performance, across all works of a contractor. */
@Component
public class FlagService {

    public ContractorScore.Flags flags(List<WorkFacts> works, ScoringRules rules, LocalDate asOf) {
        List<String> sentences = new ArrayList<>();

        long abandoned = works.stream().filter(WorkFacts::abandonedByContractor).count();
        if (abandoned > 0) {
            sentences.add("Abandoned " + count(abandoned, "work") + " through its own fault.");
        }

        LocalDate since = asOf.minusMonths(rules.delayFlagMonths());
        long delays = works.stream().flatMap(work -> work.delays().stream())
                .filter(delay -> !delay.date().isBefore(since))
                .count();
        boolean manyDelays = delays >= rules.delayFlagCount();
        if (manyDelays) {
            sentences.add("Caused " + count(delays, "delay") + " in the last " + rules.delayFlagMonths() + " months.");
        }

        boolean repeatedDefects = false;
        for (Map.Entry<DefectCategory, Set<Long>> entry : worksByDefectCategory(works).entrySet()) {
            int affected = entry.getValue().size();
            if (affected >= rules.defectFlagWorks()) {
                repeatedDefects = true;
                sentences.add("The same kind of defect (" + entry.getKey().label().toLowerCase()
                        + ") was found in " + count(affected, "work") + ".");
            }
        }
        return new ContractorScore.Flags(abandoned > 0, manyDelays, repeatedDefects, sentences);
    }

    public List<String> strengths(List<WorkFacts> works) {
        List<WorkFacts> completed = works.stream()
                .filter(work -> work.finishedOn() != null && !work.abandoned())
                .toList();
        List<String> sentences = new ArrayList<>();
        if (completed.isEmpty()) {
            return sentences;
        }
        long onTime = completed.stream().filter(work -> work.delays().isEmpty()).count();
        if (onTime > 0) {
            sentences.add("Finished " + onTime + " of " + count(completed.size(), "work")
                    + " without causing any delay.");
        }
        long clean = completed.stream().filter(work -> work.inspected() && work.defects().isEmpty()).count();
        if (clean > 0) {
            sentences.add("No contractor defects were found in " + count(clean, "inspected work") + ".");
        }
        List<WorkFacts.DefectFound> defects = works.stream().flatMap(work -> work.defects().stream()).toList();
        if (!defects.isEmpty() && defects.stream().allMatch(WorkFacts.DefectFound::fixedOnTime)) {
            sentences.add("Fixed every defect on time.");
        }
        if (works.stream().allMatch(work -> work.penalties().isEmpty())) {
            sentences.add("Has never received a penalty.");
        }
        return sentences;
    }

    private static Map<DefectCategory, Set<Long>> worksByDefectCategory(List<WorkFacts> works) {
        Map<DefectCategory, Set<Long>> found = new EnumMap<>(DefectCategory.class);
        for (WorkFacts work : works) {
            for (WorkFacts.DefectFound defect : work.defects()) {
                found.computeIfAbsent(defect.category(), category -> new HashSet<>()).add(work.workId());
            }
        }
        return found;
    }

    private static String count(long number, String word) {
        return number + " " + word + (number == 1 ? "" : "s");
    }
}
