package com.chalknboard.result.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A rank list prepared for export. Pure data; the formatter renders it. */
public record RankListReport(UUID examId, String examName, List<RankListRow> rows) {

    public RankListReport {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }

    public record RankListRow(
            @Nullable Integer rank,
            String candidateName,
            @Nullable String rollNumber,
            BigDecimal totalScore,
            BigDecimal maxPossibleScore,
            BigDecimal percentage,
            @Nullable BigDecimal percentile
    ) {
    }
}
