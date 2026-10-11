package com.chalknboard.result.application;

import java.math.BigDecimal;
import java.util.UUID;

/** One row of the admin rank list. */
public record RankListEntry(
        Integer rank,
        UUID candidateId,
        String candidateName,
        String rollNumber,
        BigDecimal totalScore,
        BigDecimal maxPossibleScore,
        BigDecimal percentage,
        BigDecimal percentile
) {
}
