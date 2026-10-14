package com.chalknboard.question.application;

import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionOption;
import com.chalknboard.shared.domain.QuestionType;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Candidate view of one question. Deliberately has no isCorrect field (HLD §5.3). */
public record QuestionForCandidate(
        UUID id,
        int index,
        int total,
        String text,
        QuestionType type,
        @Nullable Integer timeLimitSecs,
        List<Option> options
) {

    public record Option(String label, String text) {
    }

    public static QuestionForCandidate of(Question question, int index, int total, List<QuestionOption> ordered) {
        return new QuestionForCandidate(
                question.getId(),
                index,
                total,
                question.getQuestionText(),
                question.getQuestionType(),
                question.getTimeLimitSecs(),
                ordered.stream().map(o -> new Option(o.getOptionLabel(), o.getOptionText())).toList());
    }
}
