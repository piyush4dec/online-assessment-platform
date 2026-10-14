package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;

/** Returned when a candidate jumps to a question in EXAM-timer (free navigation) mode. */
public record NavigateQuestionResponse(
        SessionQuestion question,
        int questionIndex,
        long umbrellaRemainingMs
) {
}
