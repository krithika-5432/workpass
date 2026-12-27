package org.drda.passport.scoring;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.drda.passport.dispute.DisputeRepository;
import org.drda.passport.report.Cause;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportType;
import org.drda.passport.work.Work;
import org.drda.passport.work.WorkRepository;
import org.drda.passport.work.WorkStatus;
import org.springframework.stereotype.Component;

/**
 * Reads verified records and keeps only what the contractor is responsible for.
 * A record under dispute is held back: it cannot lower the score until an
 * officer has decided the dispute.
 */
@Component
class FactsLoader {

    private final WorkRepository works;
    private final ReportRepository reports;
    private final DisputeRepository disputes;

    FactsLoader(WorkRepository works, ReportRepository reports, DisputeRepository disputes) {
        this.works = works;
        this.reports = reports;
        this.disputes = disputes;
    }

    List<WorkFacts> load(Long contractorId, LocalDateTime asOf) {
        Map<Long, List<Report>> byWork = reports.findVerified(contractorId).stream()
                .filter(report -> report.counts() && !report.getVerifiedAt().isAfter(asOf))
                .collect(Collectors.groupingBy(report -> report.getWork().getId()));
        Set<Long> disputed = disputes.findDisputedReportIds(contractorId, asOf);
        return works.findByContractorIdOrderByIdAsc(contractorId).stream()
                .filter(work -> !work.getStartDate().isAfter(asOf.toLocalDate()))
                .map(work -> toFacts(work, byWork.getOrDefault(work.getId(), List.of()), disputed, asOf))
                .toList();
    }

    private static WorkFacts toFacts(Work work, List<Report> verified, Set<Long> disputed, LocalDateTime asOf) {
        List<Report> records = verified.stream().filter(record -> !disputed.contains(record.getId())).toList();
        boolean finished = work.isFinished() && !work.getFinishedOn().isAfter(asOf.toLocalDate());
        boolean abandoned = finished && work.getStatus() == WorkStatus.ABANDONED;
        Report ending = records.stream()
                .filter(record -> record.getType() == ReportType.ABANDONMENT)
                .findFirst().orElse(null);

        return new WorkFacts(work.getId(), work.getTitle(), work.getContractValue(),
                ChronoUnit.DAYS.between(work.getStartDate(), work.getOriginalDueDate()),
                finished ? work.getFinishedOn() : null,
                abandoned,
                ending != null && ending.getCause() == Cause.CONTRACTOR,
                // The visit itself is not in doubt, so a disputed inspection still counts as one.
                verified.stream().anyMatch(record -> record.getType() == ReportType.INSPECTION),
                ending == null ? null : ending.getId(),
                records.stream().filter(record -> isContractors(record, ReportType.DELAY))
                        .map(record -> new WorkFacts.Delay(record.getId(), record.getEventDate(),
                                record.getDelayDays(), record.getDelayReason().label()))
                        .toList(),
                records.stream().filter(record -> record.getType() == ReportType.INSPECTION)
                        .flatMap(record -> record.getDefects().stream())
                        .filter(defect -> defect.getCause() == Cause.CONTRACTOR)
                        .map(defect -> new WorkFacts.DefectFound(defect.getInspection().getId(),
                                defect.getCategory(), defect.getSeverity(), defect.isFixedOnTime()))
                        .toList(),
                records.stream().filter(record -> isContractors(record, ReportType.EXTENSION))
                        .map(record -> new WorkFacts.Extension(record.getId(), record.getExtraDays(),
                                record.getExtensionReason().label()))
                        .toList(),
                records.stream().filter(record -> isContractors(record, ReportType.PENALTY))
                        .map(record -> new WorkFacts.Penalty(record.getId(), record.getPenaltyAmount(),
                                record.getPenaltyReason()))
                        .toList());
    }

    private static boolean isContractors(Report record, ReportType type) {
        return record.getType() == type && record.getCause() == Cause.CONTRACTOR;
    }
}
