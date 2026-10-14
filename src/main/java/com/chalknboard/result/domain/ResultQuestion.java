package com.chalknboard.result.domain;

import com.chalknboard.shared.domain.AnswerScoring;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A question as the result context needs it to score an answer: its type, correct labels and mark
 * override. A result-local ACL view — the question aggregate never crosses the boundary.
 */
public record ResultQuestion(UUID id, QuestionType type, Set<String> correctLabels, @Nullable BigDecimal marksOverride) {

    public ResultQuestion {
        correctLabels = correctLabels == null ? Set.of() : Set.copyOf(correctLabels);
    }

    public BigDecimal scoreAnswer(List<String> selectedLabels, BigDecimal marksPerCorrect) {
        return AnswerScoring.score(type, correctLabels, selectedLabels, effectiveMarks(marksPerCorrect));
    }

    public BigDecimal maxScore(BigDecimal marksPerCorrect) {
        return AnswerScoring.maxScore(type, correctLabels.size(), effectiveMarks(marksPerCorrect));
    }

    private BigDecimal effectiveMarks(BigDecimal marksPerCorrect) {
        return marksOverride != null ? marksOverride : marksPerCorrect;
    }
}
