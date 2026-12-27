package org.drda.passport.summary;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.drda.passport.block.Block;
import org.drda.passport.block.BlockRepository;
import org.drda.passport.common.IndianFormat;
import org.drda.passport.common.NotFoundException;
import org.drda.passport.contractor.Contractor;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.report.Cause;
import org.drda.passport.report.Defect;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportType;
import org.drda.passport.scoring.ScoreSnapshot;
import org.drda.passport.scoring.ScoreSnapshotRepository;
import org.drda.passport.work.Work;
import org.drda.passport.work.WorkRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The four summaries. They count verified records that were not withdrawn and are not under dispute. */
@Service
@Transactional(readOnly = true)
public class SummaryService {

    private final ReportRepository reports;
    private final BlockRepository blocks;
    private final ContractorRepository contractors;
    private final WorkRepository works;
    private final ScoreSnapshotRepository snapshots;
    private final IndianFormat format;

    public SummaryService(ReportRepository reports, BlockRepository blocks, ContractorRepository contractors,
                          WorkRepository works, ScoreSnapshotRepository snapshots, IndianFormat format) {
        this.reports = reports;
        this.blocks = blocks;
        this.contractors = contractors;
        this.works = works;
        this.snapshots = snapshots;
        this.format = format;
    }

    public SummaryTable byName(String name, SummaryFilter filter) {
        return switch (name) {
            case "delays" -> delaysByBlock(filter);
            case "defects" -> repeatedDefects(filter);
            case "abandoned" -> abandonedWorks(filter);
            case "contractors" -> contractorSummary(filter);
            default -> throw new NotFoundException();
        };
    }

    public SummaryTable delaysByBlock(SummaryFilter filter) {
        Map<Long, List<Report>> byBlock = counted(ReportType.DELAY, filter).stream()
                .collect(Collectors.groupingBy(report -> report.getWork().getBlock().getId()));
        List<List<String>> rows = blocks.findAllByOrderByName().stream()
                .filter(block -> filter.blockId() == null || filter.blockId().equals(block.getId()))
                .map(block -> delayRow(block, byBlock.getOrDefault(block.getId(), List.of())))
                .toList();
        return new SummaryTable("delays", "Delays by block", "Days of delay in verified reports.",
                List.of("Block", "Delay reports", "Total days", "Caused by contractor", "Other causes"),
                Set.of(1, 2, 3, 4), rows);
    }

    private static List<String> delayRow(Block block, List<Report> delays) {
        int total = delays.stream().mapToInt(Report::getDelayDays).sum();
        int byContractor = delays.stream().filter(delay -> delay.getCause() == Cause.CONTRACTOR)
                .mapToInt(Report::getDelayDays).sum();
        return List.of(block.getName(), String.valueOf(delays.size()), String.valueOf(total),
                String.valueOf(byContractor), String.valueOf(total - byContractor));
    }

    /** Groups defects by contractor and category, and keeps groups seen in two or more works. */
    private SummaryTable repeatedDefects(SummaryFilter filter) {
        Map<String, List<Defect>> groups = counted(ReportType.INSPECTION, filter).stream()
                .flatMap(report -> report.getDefects().stream())
                .filter(defect -> defect.getCause() == Cause.CONTRACTOR)
                .collect(Collectors.groupingBy(defect ->
                        defect.getInspection().getWork().getContractor().getName() + "\n"
                                + defect.getCategory().label(), TreeMap::new, Collectors.toList()));
        List<List<String>> rows = groups.entrySet().stream()
                .filter(group -> worksIn(group.getValue()) >= 2)
                .map(group -> {
                    String[] key = group.getKey().split("\n");
                    long fixed = group.getValue().stream().filter(Defect::isFixedOnTime).count();
                    return List.of(key[0], key[1], String.valueOf(group.getValue().size()),
                            String.valueOf(worksIn(group.getValue())), String.valueOf(fixed));
                })
                .toList();
        return new SummaryTable("defects", "Repeated defects",
                "The same kind of contractor defect found in two or more works.",
                List.of("Contractor", "Defect type", "Defects", "Works affected", "Fixed on time"),
                Set.of(2, 3, 4), rows);
    }

    private static long worksIn(List<Defect> defects) {
        return defects.stream().map(defect -> defect.getInspection().getWork().getId()).distinct().count();
    }

    private SummaryTable abandonedWorks(SummaryFilter filter) {
        List<List<String>> rows = counted(ReportType.ABANDONMENT, filter).stream()
                .map(report -> {
                    Work work = report.getWork();
                    return List.of(work.getTitle(), work.getContractor().getName(), work.getBlock().getName(),
                            format.date(report.getEventDate()), report.getCause().label(),
                            work.getProgressPercent() + "%", format.money(work.getContractValue()));
                })
                .toList();
        return new SummaryTable("abandoned", "Abandoned works", "Works that stopped before completion, and why.",
                List.of("Work", "Contractor", "Block", "Date", "Cause", "Progress", "Contract value"),
                Set.of(5, 6), rows);
    }

    private SummaryTable contractorSummary(SummaryFilter filter) {
        Map<Long, List<Work>> byContractor = works.findAll().stream()
                .filter(work -> filter.blockId() == null || work.getBlock().getId().equals(filter.blockId()))
                .collect(Collectors.groupingBy(work -> work.getContractor().getId()));
        Map<Long, ScoreSnapshot> scores = snapshots.findAllCurrent().stream()
                .collect(Collectors.toMap(snapshot -> snapshot.getContractor().getId(), snapshot -> snapshot));
        List<List<String>> rows = contractors.findAll().stream()
                .filter(contractor -> filter.blockId() == null || byContractor.containsKey(contractor.getId()))
                .sorted(Comparator.comparing(Contractor::getName))
                .map(contractor -> contractorRow(contractor, scores.get(contractor.getId()),
                        byContractor.getOrDefault(contractor.getId(), List.of()).stream()
                                .filter(work -> work.isFinished() && filter.includes(work.getFinishedOn())).count()))
                .toList();
        return new SummaryTable("contractors", "Contractor summary",
                "Works finished in the chosen period and block, with each contractor's current score.",
                List.of("Contractor", "Registration", "Class", "Works finished", "Score", "Grade", "Flags"),
                Set.of(3, 4), rows);
    }

    private static List<String> contractorRow(Contractor contractor, ScoreSnapshot snapshot, long finished) {
        boolean scored = snapshot != null && snapshot.getScore() != null;
        return List.of(contractor.getName(), contractor.getRegistrationNumber(), contractor.getContractorClass(),
                String.valueOf(finished),
                scored ? snapshot.getScore().toPlainString() : "None",
                scored ? snapshot.getGrade().label() : "Not enough data",
                snapshot != null && snapshot.isFlagged() ? "Yes" : "No");
    }

    private List<Report> counted(ReportType type, SummaryFilter filter) {
        return reports.findCounted(type, filter.blockId(), filter.from(), filter.to());
    }
}
