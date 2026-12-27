package org.drda.passport.dispute;

import java.util.List;

import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.IndianFormat;
import org.drda.passport.common.RuleException;
import org.drda.passport.report.Cause;
import org.drda.passport.report.Defect;
import org.drda.passport.report.DefectRepository;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.report.ReportType;
import org.drda.passport.user.User;
import org.drda.passport.verification.WorkEffects;
import org.springframework.stereotype.Component;

/**
 * Never edits a verified record. It withdraws the original and, unless the
 * record is removed, saves a corrected copy that points back to it.
 */
@Component
class RecordCorrector {

    private final ReportRepository reports;
    private final DefectRepository defects;
    private final WorkEffects effects;

    RecordCorrector(ReportRepository reports, DefectRepository defects, WorkEffects effects) {
        this.reports = reports;
        this.defects = defects;
        this.effects = effects;
    }

    /** Returns the corrected copy, or null when the record was removed. */
    Report correct(Report original, Correction change, User officer) {
        Report copy = change.remove() ? null : copyWith(original, change, officer);

        effects.undo(original);
        original.setWithdrawnAt(IndiaTime.now());
        if (copy == null) {
            return null;
        }
        reports.save(copy);
        effects.apply(copy);
        // Fixes that this inspection confirmed are still confirmed by its copy.
        defects.findByFixReportId(original.getId()).forEach(defect -> {
            defect.setFixReport(copy);
            defect.setFixedOn(copy.getEventDate());
        });
        return copy;
    }

    /** Text for the audit log. */
    static String describe(Report report) {
        StringBuilder text = new StringBuilder(report.getType().label()).append(" on ")
                .append(new IndianFormat().date(report.getEventDate())).append(": ").append(report.summary());
        if (report.getCause() != null) {
            text.append(", cause ").append(report.getCause().label());
        }
        report.getDefects().forEach(defect -> text.append("; ").append(defect.getCategory().label()).append(' ')
                .append(defect.getSeverity().label()).append(", cause ").append(defect.getCause().label()));
        return text.toString();
    }

    private static Report copyWith(Report original, Correction change, User officer) {
        Report copy = new Report();
        copy.setWork(original.getWork());
        copy.setType(original.getType());
        copy.setEventDate(change.eventDate() == null ? original.getEventDate() : change.eventDate());
        copy.setDescription(original.getDescription());
        copy.setCreatedBy(original.getCreatedBy());
        copy.setVerifiedBy(officer);
        copy.setVerifiedAt(IndiaTime.now());
        copy.setStatus(ReportStatus.VERIFIED);
        copy.setCorrects(original);
        copy.setCause(change.cause() == null ? original.getCause() : change.cause());

        copy.setDelayDays(original.getDelayDays());
        copy.setDelayReason(original.getDelayReason());
        copy.setExtraDays(original.getExtraDays());
        copy.setExtensionReason(original.getExtensionReason());
        copy.setPenaltyAmount(original.getPenaltyAmount());
        copy.setPenaltyReason(original.getPenaltyReason());
        copy.setOrderNumber(original.getOrderNumber());
        copy.setInspectionResult(original.getInspectionResult());
        copy.setNotes(original.getNotes());

        checkDate(copy);
        if (change.days() != null) {
            if (change.days() < 1 || change.days() > 3650) {
                throw new RuleException("Enter days from 1 to 3650, or remove the record.");
            }
            if (copy.getType() == ReportType.DELAY) {
                copy.setDelayDays(change.days());
            } else if (copy.getType() == ReportType.EXTENSION) {
                copy.setExtraDays(change.days());
            }
        }
        if (change.amount() != null && copy.getType() == ReportType.PENALTY) {
            if (change.amount().signum() <= 0 || change.amount().scale() > 2
                    || change.amount().compareTo(copy.getWork().getContractValue()) > 0) {
                throw new RuleException("Enter an amount above 0 that is not more than the contract value.");
            }
            copy.setPenaltyAmount(change.amount());
        }
        copyDefects(original, change, copy);
        if (describe(copy).equals(describe(original))) {
            throw new RuleException("Change at least one value, or choose to remove the record.");
        }
        return copy;
    }

    private static void checkDate(Report copy) {
        if (copy.getEventDate().isAfter(IndiaTime.today())
                || copy.getEventDate().isBefore(copy.getWork().getStartDate())) {
            throw new RuleException("The corrected date must be between the start of the work and today.");
        }
    }

    private static void copyDefects(Report original, Correction change, Report copy) {
        List<Defect> before = original.getDefects();
        for (int i = 0; i < before.size(); i++) {
            Defect old = before.get(i);
            Defect defect = new Defect();
            defect.setCategory(old.getCategory());
            defect.setSeverity(valueAt(change.defectSeverities(), i, old.getSeverity()));
            Cause cause = valueAt(change.defectCauses(), i, old.getCause());
            defect.setCause(cause);
            defect.setDescription(old.getDescription());
            defect.setFixDueDate(old.getFixDueDate());
            defect.setFixedOn(old.getFixedOn());
            defect.setFixReport(old.getFixReport());
            copy.addDefect(defect);
        }
    }

    private static <T> T valueAt(List<T> values, int index, T otherwise) {
        return values == null || index >= values.size() || values.get(index) == null ? otherwise : values.get(index);
    }
}
