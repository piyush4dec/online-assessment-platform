package com.chalknboard.result.application;

import java.math.BigDecimal;
import java.util.UUID;

/** Per-question response analysis for admins. Accuracy is correct/(correct+incorrect). */
public record QuestionAnalysisEntry(
        UUID questionId,
        int correctCount,
        int incorrectCount,
        int unansweredCount,
        BigDecimal accuracy
) {
}
