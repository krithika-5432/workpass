package org.drda.passport.trail;

import java.time.LocalDateTime;

/** One step in the life of a record: who did what, and when. */
public record TrailStep(LocalDateTime time, String who, String role, String what, String icon, String detail) {
}
