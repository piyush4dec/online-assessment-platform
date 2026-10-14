package com.chalknboard.question.application;

import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record QuestionCommand(
        String text,
        QuestionType type,
        List<OptionCommand> options,
        @Nullable Integer timeLimitSecs,
        @Nullable BigDecimal marksOverride
) {
}
