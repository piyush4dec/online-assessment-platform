package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;
import com.chalknboard.shared.domain.TimerMode;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Handed to the client on start and reconnect. */
public record StartSessionResponse(
        UUID sessionId,
        String token,
        /** First question; {@code null} when the exam has no questions yet. */
        @Nullable SessionQuestion question,
        long umbrellaRemainingMs,
        int defaultQuestionSecs,
        TimerMode timerMode,
        int totalQuestions
) {
}
