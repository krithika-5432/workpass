package org.drda.passport.analytics;

import java.math.BigDecimal;
import java.util.List;

/** One block in the comparison. A value is null when there is nothing to measure yet. */
public record BlockFigures(Long blockId, String name, int works, int completed, int abandoned, int overdue,
                           Integer onTimePercent, BigDecimal averageScore, int delayDays, int contractorDelayDays,
                           int defects, List<String> problems) {
}
