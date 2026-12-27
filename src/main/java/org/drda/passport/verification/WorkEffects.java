package org.drda.passport.verification;

import org.drda.passport.common.RuleException;
import org.drda.passport.report.Report;
import org.drda.passport.work.Work;
import org.drda.passport.work.WorkStatus;
import org.springframework.stereotype.Component;

/** What a verified record changes on its work, and how to take that change back. */
@Component
public class WorkEffects {

    public void apply(Report report) {
        Work work = report.getWork();
        switch (report.getType()) {
            case EXTENSION -> work.setCurrentDueDate(work.getCurrentDueDate().plusDays(report.getExtraDays()));
            case COMPLETION -> {
                finish(work, WorkStatus.COMPLETED, report);
                work.setProgressPercent(100);
            }
            case ABANDONMENT -> finish(work, WorkStatus.ABANDONED, report);
            case INSPECTION, DELAY, PENALTY -> { }
        }
    }

    public void undo(Report report) {
        Work work = report.getWork();
        switch (report.getType()) {
            case EXTENSION -> work.setCurrentDueDate(work.getCurrentDueDate().minusDays(report.getExtraDays()));
            case COMPLETION, ABANDONMENT -> {
                work.setStatus(WorkStatus.IN_PROGRESS);
                work.setFinishedOn(null);
            }
            case INSPECTION, DELAY, PENALTY -> { }
        }
    }

    private static void finish(Work work, WorkStatus status, Report report) {
        if (work.isFinished()) {
            throw new RuleException("This work is already " + work.getStatus().label().toLowerCase() + ".");
        }
        work.setStatus(status);
        work.setFinishedOn(report.getEventDate());
    }
}
