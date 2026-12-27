package org.drda.passport.scoring;

import java.math.BigDecimal;

/**
 * One line of the answer to "why not 100?". "points" is how much this one
 * record takes away from the contractor's final score.
 */
public record LostPoints(Long workId, String work, String part, String text, Long recordId, BigDecimal points) {
}
