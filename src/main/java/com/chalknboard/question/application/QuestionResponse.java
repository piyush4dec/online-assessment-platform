package com.chalknboard.question.application;

import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionOption;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Admin view of a question. Includes the answer key; never sent to candidates. */
public record QuestionResponse(
        UUID id,
        String text,
        QuestionType type,
        @Nullable Integer displayOrder,
        @Nullable Integer timeLimitSecs,
        @Nullable BigDecimal marksOverride,
        List<Option> options
) {

    public record Option(String label, String text, boolean correct) {
    }

    public static QuestionResponse from(Question question) {
        return new QuestionResponse(
                question.getId(),
                question.getQuestionText(),
                question.getQuestionType(),
                question.getDisplayOrder(),
                question.getTimeLimitSecs(),
                question.getMarksOverride(),
                question.getOptions().stream()
                        .map(QuestionResponse::toOption)
                        .toList());
    }

    private static Option toOption(QuestionOption option) {
        return new Option(option.getOptionLabel(), option.getOptionText(), option.isCorrect());
    }
}
