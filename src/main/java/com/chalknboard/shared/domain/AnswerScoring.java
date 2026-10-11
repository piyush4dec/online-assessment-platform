package com.chalknboard.shared.domain;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The single scoring policy used by both the question aggregate and result computation.
 * <ul>
 *   <li>MCQ_SINGLE / TRUE_FALSE: full marks only for an exact match of the correct label set.</li>
 *   <li>MCQ_MULTI: one mark-unit per correctly selected option; wrong picks carry no penalty (PRD F3).</li>
 * </ul>
 */
public final class AnswerScoring {

    private AnswerScoring() {
    }

    public static BigDecimal score(QuestionType type, Set<String> correctLabels,
                                   List<String> selectedLabels, BigDecimal marks) {
        if (selectedLabels == null || selectedLabels.isEmpty()) {
            return BigDecimal.ZERO;
        }
        Set<String> selected = new HashSet<>(selectedLabels);
        selected.remove(null);
        return switch (type) {
            case MCQ_SINGLE, TRUE_FALSE -> selected.equals(correctLabels) ? marks : BigDecimal.ZERO;
            case MCQ_MULTI -> marks.multiply(BigDecimal.valueOf(
                    selected.stream().filter(correctLabels::contains).count()));
        };
    }

    public static BigDecimal maxScore(QuestionType type, int correctCount, BigDecimal marks) {
        return switch (type) {
            case MCQ_SINGLE, TRUE_FALSE -> marks;
            case MCQ_MULTI -> marks.multiply(BigDecimal.valueOf(correctCount));
        };
    }
}
