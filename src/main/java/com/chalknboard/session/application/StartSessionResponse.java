package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;
import com.chalknboard.shared.domain.TimerMode;
import java.util.UUID;

/** Handed to the client on start and reconnect. */
public record StartSessionResponse(
        UUID sessionId,
        String token,
        SessionQuestion question,
        long umbrellaRemainingMs,
        int defaultQuestionSecs,
        TimerMode timerMode,
        int totalQuestions
) {
}
