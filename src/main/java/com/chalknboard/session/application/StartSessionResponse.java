package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;
import java.util.UUID;

/** Handed to the client on start and reconnect. */
public record StartSessionResponse(
        UUID sessionId,
        String token,
        SessionQuestion question,
        long umbrellaRemainingMs,
        int defaultQuestionSecs
) {
}
