package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.drda.passport.report.DefectCategory;
import org.drda.passport.report.Severity;

/**
 * What we know about one work, taken from verified records only. Problems that
 * were outside the contractor's control are already left out.
 * finishedOn is empty while the work is going on.
 */
public record WorkFacts(Long workId, String title, BigDecimal contractValue, long originalDays,
                        LocalDate finishedOn, boolean abandoned, boolean contractorsFault, boolean inspected,
                        Long endingRecordId, List<Delay> delays, List<DefectFound> defects,
                        List<Extension> extensions, List<Penalty> penalties) {

    public record Delay(Long recordId, LocalDate date, int days, String reason) {
    }

    public record DefectFound(Long recordId, DefectCategory category, Severity severity, boolean fixedOnTime) {
    }

    public record Extension(Long recordId, int extraDays, String reason) {
    }

    public record Penalty(Long recordId, BigDecimal amount, String reason) {
    }

    public boolean abandonedByContractor() {
        return abandoned && contractorsFault;
    }
}
