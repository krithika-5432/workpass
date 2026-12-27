package org.drda.passport.work;

import java.time.LocalDate;

import org.drda.passport.common.IndiaTime;

/** The search box and filters above the list of works. "due" is overdue, soon or empty. */
public record WorkFilter(String q, Long blockId, WorkStatus status, String due, Boolean active, Long contractorId) {

    public static final int SOON_DAYS = 30;

    public WorkFilter {
        q = q == null ? "" : q.trim();
        due = due == null ? "" : due;
        active = active != null && active;
    }

    public static WorkFilter ofDue(String due) {
        return new WorkFilter("", null, null, due, false, null);
    }

    public static WorkFilter activeOnly() {
        return new WorkFilter("", null, null, "", true, null);
    }

    boolean onlyActive() {
        return active || isDue("overdue") || isDue("soon");
    }

    LocalDate dueFrom() {
        return isDue("soon") ? IndiaTime.today() : null;
    }

    LocalDate dueTo() {
        if (isDue("overdue")) {
            return IndiaTime.today().minusDays(1);
        }
        return isDue("soon") ? IndiaTime.today().plusDays(SOON_DAYS) : null;
    }

    private boolean isDue(String wanted) {
        return due.equals(wanted);
    }
}
