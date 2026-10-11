package com.chalknboard.result.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** A rank list prepared for export. Pure data; the formatter renders it. */
public record RankListReport(UUID examId, String examName, List<RankListRow> rows) {

    public RankListReport {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }

    public record RankListRow(
            int rank,
            String candidateName,
            String rollNumber,
            BigDecimal totalScore,
            BigDecimal maxPossibleScore,
            BigDecimal percentage,
            BigDecimal percentile
    ) {
    }
}
