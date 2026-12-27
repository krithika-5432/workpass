package org.drda.passport.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.drda.passport.block.Block;
import org.drda.passport.block.BlockRepository;
import org.drda.passport.common.Labelled;
import org.drda.passport.report.Cause;
import org.drda.passport.report.Defect;
import org.drda.passport.report.Report;
import org.drda.passport.report.ReportRepository;
import org.drda.passport.report.ReportType;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.scoring.ScoreSnapshotRepository;
import org.drda.passport.work.Work;
import org.drda.passport.work.WorkRepository;
import org.drda.passport.work.WorkStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compares the blocks. It uses verified records only, and leaves out records
 * under dispute, the same as the score does.
 */
@Service
@Transactional(readOnly = true)
public class BlockAnalytics {

    /** A problem is "repeated" when it is seen in this many works of a block. */
    static final int REPEATED = 2;

    private final BlockRepository blocks;
    private final WorkRepository works;
    private final ReportRepository reports;
    private final ScoreSnapshotRepository snapshots;
    private final ScoreService scores;

    public BlockAnalytics(BlockRepository blocks, WorkRepository works, ReportRepository reports,
                          ScoreSnapshotRepository snapshots, ScoreService scores) {
        this.blocks = blocks;
        this.works = works;
        this.reports = reports;
        this.snapshots = snapshots;
        this.scores = scores;
    }

    public List<BlockFigures> compare() {
        Map<Long, List<Work>> worksByBlock = works.findAll().stream()
                .collect(Collectors.groupingBy(work -> work.getBlock().getId()));
        Map<Long, List<Report>> delays = byBlock(ReportType.DELAY);
        Map<Long, List<Report>> inspections = byBlock(ReportType.INSPECTION);
        Map<Long, List<Report>> abandonments = byBlock(ReportType.ABANDONMENT);
        Map<Long, BigDecimal> workScores = new HashMap<>();
        snapshots.findAllCurrent().forEach(snapshot -> scores.read(snapshot).works()
                .forEach(work -> workScores.put(work.workId(), work.score())));

        return blocks.findAllByOrderByName().stream()
                .map(block -> figures(block, worksByBlock.getOrDefault(block.getId(), List.of()), workScores,
                        delays.getOrDefault(block.getId(), List.of()),
                        inspections.getOrDefault(block.getId(), List.of()).stream()
                                .flatMap(report -> report.getDefects().stream()).toList(),
                        abandonments.getOrDefault(block.getId(), List.of()).size()))
                .toList();
    }

    private static BlockFigures figures(Block block, List<Work> works, Map<Long, BigDecimal> workScores,
                                        List<Report> delays, List<Defect> defects, int abandoned) {
        List<Work> completed = works.stream().filter(work -> work.getStatus() == WorkStatus.COMPLETED).toList();
        long onTime = completed.stream()
                .filter(work -> !work.getFinishedOn().isAfter(work.getOriginalDueDate())).count();
        List<BigDecimal> found = works.stream().map(work -> workScores.get(work.getId()))
                .filter(score -> score != null).toList();

        List<String> problems = new ArrayList<>();
        if (abandoned >= REPEATED) {
            problems.add(abandoned + " works were abandoned.");
        }
        repeated(delays, Report::getDelayReason, report -> report.getWork().getId())
                .forEach((reason, count) -> problems.add("Delays in " + count + " works: " + reason + "."));
        repeated(defects, Defect::getCategory, defect -> defect.getInspection().getWork().getId())
                .forEach((category, count) -> problems.add("Defects in " + count + " works: " + category + "."));

        return new BlockFigures(block.getId(), block.getName(), works.size(), completed.size(), abandoned,
                (int) works.stream().filter(Work::isOverdue).count(),
                completed.isEmpty() ? null : Math.toIntExact(Math.round(100.0 * onTime / completed.size())),
                found.isEmpty() ? null : found.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(found.size()), 1, RoundingMode.HALF_UP),
                days(delays), days(delays.stream().filter(delay -> delay.getCause() == Cause.CONTRACTOR).toList()),
                defects.size(), problems);
    }

    /** Groups by kind, counts the different works in each group, and keeps the repeated ones. */
    private static <T> Map<String, Long> repeated(List<T> items, Function<T, Labelled> kind,
                                                  Function<T, Long> workId) {
        Map<String, Long> counts = new TreeMap<>();
        items.stream().collect(Collectors.groupingBy(item -> kind.apply(item).label().toLowerCase()))
                .forEach((label, group) -> {
                    long different = group.stream().map(workId).distinct().count();
                    if (different >= REPEATED) {
                        counts.put(label, different);
                    }
                });
        return counts;
    }

    private static int days(List<Report> delays) {
        return delays.stream().mapToInt(Report::getDelayDays).sum();
    }

    private Map<Long, List<Report>> byBlock(ReportType type) {
        return reports.findCounted(type, null, null, null).stream()
                .collect(Collectors.groupingBy(report -> report.getWork().getBlock().getId()));
    }
}
