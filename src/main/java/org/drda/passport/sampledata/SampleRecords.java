package org.drda.passport.sampledata;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import org.drda.passport.block.Block;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.common.IndianFormat;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.evidence.EvidenceService;
import org.drda.passport.report.Cause;
import org.drda.passport.report.Defect;
import org.drda.passport.report.DefectCategory;
import org.drda.passport.report.DelayReason;
import org.drda.passport.report.InspectionResult;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportStatus;
import org.drda.passport.report.ReportType;
import org.drda.passport.report.Severity;
import org.drda.passport.user.User;
import org.drda.passport.verification.WorkEffects;
import org.drda.passport.work.ProgressRepository;
import org.drda.passport.work.ProgressUpdate;
import org.drda.passport.work.Work;
import org.drda.passport.work.WorkRepository;
import org.drda.passport.work.WorkStatus;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Small building steps for the sample works, so that SampleData reads like a list of events. */
@Component
@Profile("demo")
class SampleRecords {

    private final WorkRepository works;
    private final ReportRepository reports;
    private final ProgressRepository progress;
    private final EvidenceService evidence;
    private final WorkEffects effects;
    private final IndianFormat format = new IndianFormat();

    SampleRecords(WorkRepository works, ReportRepository reports, ProgressRepository progress,
                  EvidenceService evidence, WorkEffects effects) {
        this.works = works;
        this.reports = reports;
        this.progress = progress;
        this.evidence = evidence;
        this.effects = effects;
    }

    Work work(String title, Contractor contractor, Block block, User engineer, long value, int startedDaysAgo,
              int plannedDays) {
        LocalDate start = IndiaTime.today().minusDays(startedDaysAgo);
        Work work = new Work();
        work.setTitle(title);
        work.setContractor(contractor);
        work.setBlock(block);
        work.setEngineer(engineer);
        work.setContractValue(BigDecimal.valueOf(value));
        work.setStartDate(start);
        work.setOriginalDueDate(start.plusDays(plannedDays));
        work.setCurrentDueDate(start.plusDays(plannedDays));
        work.setCreatedAt(start.minusDays(20).atTime(11, 0));
        work.setStatus(startedDaysAgo > 0 ? WorkStatus.IN_PROGRESS : WorkStatus.AWARDED);
        return works.save(work);
    }

    void progress(Work work, int daysAgo, int percent, String note) {
        ProgressUpdate update = new ProgressUpdate();
        update.setWork(work);
        update.setPercent(percent);
        update.setNote(note);
        update.setCreatedBy(work.getEngineer());
        update.setCreatedAt(IndiaTime.today().minusDays(daysAgo).atTime(16, 30));
        progress.save(update);
        work.setProgressPercent(percent);
    }

    // ---- Verified records. "day" counts from the start of the work.

    Report inspection(Work work, int day, String notes, Defect... defects) {
        return verified(work, ReportType.INSPECTION, day, report -> fillInspection(report, notes, defects));
    }

    /** A later inspection that confirms earlier defects were repaired. */
    void fixed(Work work, int day, Report earlier) {
        Report check = inspection(work, day, "Checked the earlier defects. The repairs are complete and sound.");
        earlier.getDefects().forEach(defect -> {
            defect.setFixedOn(check.getEventDate());
            defect.setFixReport(check);
        });
    }

    Defect defect(DefectCategory category, Severity severity, String description) {
        Defect defect = new Defect();
        defect.setCategory(category);
        defect.setSeverity(severity);
        defect.setCause(Cause.CONTRACTOR);
        defect.setDescription(description);
        return defect;
    }

    Report delay(Work work, int day, int days, DelayReason reason, Cause cause) {
        return verified(work, ReportType.DELAY, day, report -> fillDelay(report, days, reason, cause));
    }

    void extension(Work work, int day, int days, DelayReason reason, Cause cause) {
        verified(work, ReportType.EXTENSION, day, report -> {
            report.setExtraDays(days);
            report.setExtensionReason(reason);
            report.setCause(cause);
        });
    }

    void penalty(Work work, int day, long amount, String reason) {
        verified(work, ReportType.PENALTY, day, report -> {
            report.setPenaltyAmount(BigDecimal.valueOf(amount));
            report.setPenaltyReason(reason);
            report.setOrderNumber("DRDA/P/" + report.getEventDate().getYear() + "/" + (100 + work.getId()));
            report.setCause(Cause.CONTRACTOR);
        });
    }

    void complete(Work work, int day) {
        verified(work, ReportType.COMPLETION, day,
                report -> report.setDescription("Final measurement was taken and the work was handed over."));
    }

    void abandon(Work work, int day, Cause cause, String description) {
        verified(work, ReportType.ABANDONMENT, day, report -> {
            report.setCause(cause);
            report.setDescription(description);
        });
    }

    // ---- Reports that are not verified

    Report undecided(Work work, ReportType type, ReportStatus status, int daysAgo, Consumer<Report> details) {
        Report report = report(work, type, IndiaTime.today().minusDays(daysAgo), details);
        report.setStatus(status);
        report.setCreatedAt(report.getEventDate().atTime(17, 45));
        reports.save(report);
        photo(report);
        return report;
    }

    void fillInspection(Report report, String notes, Defect... defects) {
        report.setNotes(notes);
        report.setInspectionResult(defects.length == 0
                ? InspectionResult.SATISFACTORY : InspectionResult.DEFECTS_FOUND);
        for (Defect defect : defects) {
            defect.setFixDueDate(report.getEventDate().plusDays(30));
            report.addDefect(defect);
        }
    }

    void fillDelay(Report report, int days, DelayReason reason, Cause cause) {
        report.setDelayDays(days);
        report.setDelayReason(reason);
        report.setCause(cause);
    }

    private Report verified(Work work, ReportType type, int day, Consumer<Report> details) {
        Report report = report(work, type, work.getStartDate().plusDays(day), details);
        report.setStatus(ReportStatus.VERIFIED);
        report.setCreatedAt(report.getEventDate().atTime(17, 15));
        report.setVerifiedBy(work.getBlock().getReviewingOfficer());
        report.setVerifiedAt(report.getEventDate().plusDays(2).atTime(11, 20));
        reports.save(report);
        effects.apply(report);
        if (type == ReportType.INSPECTION) {
            photo(report);
        }
        return report;
    }

    private static Report report(Work work, ReportType type, LocalDate date, Consumer<Report> details) {
        Report report = new Report();
        report.setWork(work);
        report.setType(type);
        report.setEventDate(date);
        report.setCreatedBy(work.getEngineer());
        details.accept(report);
        return report;
    }

    /** Attaches one identical file to both records. */
    void samePhoto(Report first, Report second) {
        SamplePhoto photo = SamplePhoto.of("Drain outlet", format.date(first.getEventDate()));
        evidence.storeForReport(List.of(photo), first, first.getCreatedBy());
        evidence.storeForReport(List.of(photo), second, second.getCreatedBy());
    }

    private void photo(Report report) {
        evidence.storeForReport(List.of(SamplePhoto.of(report.getWork().getTitle(),
                format.date(report.getEventDate()))), report, report.getCreatedBy());
    }
}
