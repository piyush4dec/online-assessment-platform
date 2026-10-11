package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;
import java.util.UUID;

/** Snapshot used by the client to resync after a reconnect or refresh. */
public record SessionStatusResponse(
        UUID sessionId,
        String status,
        long remainingMs,
        int currentQuestionIdx,
        SessionQuestion question
) {
}
