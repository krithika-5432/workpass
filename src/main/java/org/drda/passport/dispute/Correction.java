package org.drda.passport.dispute;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.drda.passport.report.Cause;
import org.drda.passport.report.Severity;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * What an officer types when accepting a dispute. "remove" withdraws the whole
 * record. Otherwise the other fields replace the original values. The two lists
 * have one entry for each defect of an inspection, in order.
 */
public record Correction(Boolean remove, Cause cause, Integer days, BigDecimal amount,
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDate,
                         List<Cause> defectCauses, List<Severity> defectSeverities) {

    // An unticked box is not sent at all.
    public Correction {
        remove = remove != null && remove;
    }

    static Correction removal() {
        return new Correction(true, null, null, null, null, null, null);
    }
}
