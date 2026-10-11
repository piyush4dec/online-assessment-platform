package com.chalknboard.session.domain;

import com.chalknboard.shared.domain.QuestionType;
import java.util.List;
import java.util.UUID;

/** Candidate-safe question view. Like the question context's own view, it never carries an answer key. */
public record SessionQuestion(
        UUID id,
        int index,
        int total,
        String text,
        QuestionType type,
        Integer timeLimitSecs,
        List<Option> options
) {

    public record Option(String label, String text) {
    }
}
