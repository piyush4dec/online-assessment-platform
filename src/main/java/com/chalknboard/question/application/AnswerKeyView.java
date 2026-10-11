package com.chalknboard.question.application;

import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/** Scoring inputs for one question, exposed to the result context through the query port. */
public record AnswerKeyView(UUID questionId, QuestionType type, Set<String> correctLabels, BigDecimal marksOverride) {
}
