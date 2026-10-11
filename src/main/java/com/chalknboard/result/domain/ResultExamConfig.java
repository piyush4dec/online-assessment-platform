package com.chalknboard.result.domain;

import java.math.BigDecimal;

/** The exam settings scoring depends on. A result-local ACL view. */
public record ResultExamConfig(BigDecimal marksPerCorrect, boolean showCorrectAnswers) {
}
