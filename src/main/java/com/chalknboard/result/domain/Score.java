package com.chalknboard.result.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A candidate's score, plus the percentage of the maximum. Immutable value object. */
public record Score(BigDecimal total, BigDecimal maxPossible, BigDecimal percentage) {

    private static final int PERCENTAGE_SCALE = 2;

    public static Score compute(BigDecimal total, BigDecimal maxPossible) {
        BigDecimal safeTotal = total == null ? BigDecimal.ZERO : total;
        BigDecimal safeMax = maxPossible == null ? BigDecimal.ZERO : maxPossible;
        BigDecimal pct = safeMax.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : safeTotal.divide(safeMax, 6, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100))
                        .setScale(PERCENTAGE_SCALE, RoundingMode.HALF_UP);
        return new Score(safeTotal, safeMax, pct);
    }
}
