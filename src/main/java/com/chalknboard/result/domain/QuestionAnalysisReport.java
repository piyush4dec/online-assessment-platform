package com.chalknboard.result.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** A per-question analysis prepared for export. Pure data; the formatter renders it. */
public record QuestionAnalysisReport(UUID examId, String examName, List<QuestionAnalysisRow> rows) {

    public QuestionAnalysisReport {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }

    public record QuestionAnalysisRow(
            UUID questionId,
            int correctCount,
            int incorrectCount,
            int unansweredCount,
            BigDecimal accuracy
    ) {
    }
}
