package com.chalknboard.session.application;

import com.chalknboard.session.domain.SessionQuestion;
import com.chalknboard.shared.domain.TimerMode;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Snapshot used by the client to resync after a reconnect or refresh. {@code answeredQuestionIds} and
 * {@code skippedQuestionIds} let the candidate rebuild the question navigator grid without local state.
 */
public record SessionStatusResponse(
        UUID sessionId,
        String status,
        long remainingMs,
        int currentQuestionIdx,
        /** {@code null} when the session has just ended or the question could not be loaded. */
        @Nullable SessionQuestion question,
        List<UUID> answeredQuestionIds,
        List<UUID> skippedQuestionIds,
        TimerMode timerMode,
        int totalQuestions
) {
}
