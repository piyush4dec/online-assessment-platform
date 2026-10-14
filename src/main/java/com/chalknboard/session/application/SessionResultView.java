package com.chalknboard.session.application;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Finished attempt, as the result context needs to see it. A session-local ACL view. */
public record SessionResultView(
        UUID sessionId,
        UUID candidateId,
        UUID institutionId,
        Instant startedAt,
        @Nullable Instant completedAt
) {
}
