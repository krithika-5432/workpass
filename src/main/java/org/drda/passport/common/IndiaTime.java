package org.drda.passport.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/** The date and time in India, whatever the computer's own time zone is. */
public final class IndiaTime {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private IndiaTime() {
    }

    public static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(INDIA).truncatedTo(ChronoUnit.SECONDS);
    }
}
