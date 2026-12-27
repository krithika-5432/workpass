package org.drda.passport.scoring;

import java.math.BigDecimal;
import java.util.stream.Stream;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Every weight and limit used in a score. A record cannot change after it is made. */
@Embeddable
public record ScoringRules(
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal timeWeight,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal qualityWeight,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal completionWeight,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal extensionWeight,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal penaltyWeight,

        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal delayMultiplier,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal minorDeduction,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal majorDeduction,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal criticalDeduction,
        @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal fixedRefund,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal extensionDeduction,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal penaltyMultiplier,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal abandonedWorkCap,

        @NotNull @DecimalMin("1") @DecimalMax("9999999999999") BigDecimal mediumWorkFrom,
        @NotNull @DecimalMin("1") @DecimalMax("9999999999999") BigDecimal largeWorkAbove,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") BigDecimal smallWorkFactor,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") BigDecimal mediumWorkFactor,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") BigDecimal largeWorkFactor,

        @NotNull @Min(1) @Max(50) Integer recentUnderYears,
        @NotNull @Min(1) @Max(50) Integer oldAboveYears,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") BigDecimal recentFactor,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") BigDecimal middleFactor,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") BigDecimal oldFactor,

        @NotNull @Min(1) @Max(50) Integer minimumWorks,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal excellentFrom,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal goodFrom,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal attentionFrom,
        @NotNull @Min(1) @Max(50) Integer delayFlagCount,
        @NotNull @Min(1) @Max(120) Integer delayFlagMonths,
        @NotNull @Min(1) @Max(50) Integer defectFlagWorks) {

    @AssertTrue(message = "The five weights must total 100.")
    public boolean isWeightsTotal() {
        if (Stream.of(timeWeight, qualityWeight, completionWeight, extensionWeight, penaltyWeight)
                .anyMatch(weight -> weight == null)) {
            return true;
        }
        return timeWeight.add(qualityWeight).add(completionWeight).add(extensionWeight).add(penaltyWeight)
                .compareTo(BigDecimal.valueOf(100)) == 0;
    }

    @AssertTrue(message = "Grade limits must go down: Excellent, then Good, then Needs attention. "
            + "Size and age limits must go up.")
    public boolean isLimitsInOrder() {
        if (Stream.of(excellentFrom, goodFrom, attentionFrom, mediumWorkFrom, largeWorkAbove,
                recentUnderYears, oldAboveYears).anyMatch(value -> value == null)) {
            return true;
        }
        return excellentFrom.compareTo(goodFrom) > 0 && goodFrom.compareTo(attentionFrom) > 0
                && largeWorkAbove.compareTo(mediumWorkFrom) > 0 && oldAboveYears > recentUnderYears;
    }
}
