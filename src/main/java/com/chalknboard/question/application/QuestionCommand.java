package com.chalknboard.question.application;

import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;

public record QuestionCommand(
        String text,
        QuestionType type,
        List<OptionCommand> options,
        Integer timeLimitSecs,
        BigDecimal marksOverride
) {
}
