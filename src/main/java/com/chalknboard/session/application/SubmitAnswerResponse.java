package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * {@code question} is null and {@code submitted} true when the last answer completed the exam.
 * {@code correct} and {@code correctOptions} are included only when {@code showAnswerFeedback} is true.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SubmitAnswerResponse(
        SessionQuestion question,
        long remainingMs,
        boolean submitted,
        Boolean correct,
        List<String> correctOptions
) {
    public SubmitAnswerResponse(SessionQuestion question, long remainingMs, boolean submitted) {
        this(question, remainingMs, submitted, null, null);
    }

    public SubmitAnswerResponse(SessionQuestion question, long remainingMs, boolean submitted,
            Boolean correct, List<String> correctOptions) {
        this.question = question;
        this.remainingMs = remainingMs;
        this.submitted = submitted;
        this.correct = correct;
        this.correctOptions = correctOptions == null ? null : List.copyOf(correctOptions);
    }
}
