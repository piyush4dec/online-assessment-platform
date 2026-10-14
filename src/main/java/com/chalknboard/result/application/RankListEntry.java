package com.chalknboard.result.application;

import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One row of the admin rank list. */
public record RankListEntry(
        @Nullable Integer rank,
        UUID candidateId,
        String candidateName,
        @Nullable String rollNumber,
        BigDecimal totalScore,
        BigDecimal maxPossibleScore,
        BigDecimal percentage,
        @Nullable BigDecimal percentile
) {
}
