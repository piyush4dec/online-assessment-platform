package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;

/** {@code question} is null and {@code submitted} true when the last answer completed the exam. */
public record SubmitAnswerResponse(SessionQuestion question, long remainingMs, boolean submitted) {
}
