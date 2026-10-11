package com.chalknboard.result.application;

import com.chalknboard.result.domain.ExamSummary;
import java.math.BigDecimal;
import java.time.Instant;

/** Admin-facing roll-up for an exam. */
public record ExamSummaryResponse(
        int totalRegistered,
        int totalStarted,
        int totalCompleted,
        int totalNotStarted,
        BigDecimal avgScore,
        BigDecimal highestScore,
        BigDecimal lowestScore,
        Instant computedAt
) {

    public static ExamSummaryResponse from(ExamSummary summary) {
        return new ExamSummaryResponse(
                summary.totalRegistered(),
                summary.totalStarted(),
                summary.totalCompleted(),
                summary.totalNotStarted(),
                summary.avgScore(),
                summary.highestScore(),
                summary.lowestScore(),
                summary.computedAt());
    }
}
