package com.chalknboard.result.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Post-exam roll-up for an exam: participation and score distribution. */
public record ExamSummary(
        UUID id,
        UUID examId,
        int totalRegistered,
        int totalStarted,
        int totalCompleted,
        int totalNotStarted,
        BigDecimal avgScore,
        BigDecimal highestScore,
        BigDecimal lowestScore,
        Instant computedAt
) {

    public static ExamSummary compute(UUID examId, List<CandidateResult> results, int totalRegistered,
                                      int totalStarted, Instant computedAt) {
        int completed = results.size();
        BigDecimal average = BigDecimal.ZERO;
        BigDecimal highest = BigDecimal.ZERO;
        BigDecimal lowest = BigDecimal.ZERO;
        if (completed > 0) {
            BigDecimal sum = results.stream()
                    .map(r -> r.getScore().total())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            average = sum.divide(BigDecimal.valueOf(completed), 2, RoundingMode.HALF_UP);
            highest = results.stream().map(r -> r.getScore().total())
                    .max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
            lowest = results.stream().map(r -> r.getScore().total())
                    .min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        }
        int notStarted = Math.max(0, totalRegistered - totalStarted);
        return new ExamSummary(UUID.randomUUID(), examId, totalRegistered, totalStarted, completed, notStarted,
                average, highest, lowest, computedAt);
    }

    public static ExamSummary reconstitute(UUID id, UUID examId, int totalRegistered, int totalStarted,
                                           int totalCompleted, int totalNotStarted, BigDecimal avgScore,
                                           BigDecimal highestScore, BigDecimal lowestScore, Instant computedAt) {
        return new ExamSummary(id, examId, totalRegistered, totalStarted, totalCompleted, totalNotStarted,
                avgScore, highestScore, lowestScore, computedAt);
    }
}
