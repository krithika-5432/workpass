package org.drda.passport.summary;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

public record SummaryFilter(@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, Long blockId) {

    public static SummaryFilter none() {
        return new SummaryFilter(null, null, null);
    }

    boolean includes(LocalDate date) {
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }
}
