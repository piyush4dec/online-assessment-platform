package com.chalknboard.result.domain;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A completed attempt as the result context sees it. A result-local ACL view. */
public record ResultSession(
        UUID sessionId,
        UUID candidateId,
        UUID institutionId,
        Instant startedAt,
        @Nullable Instant completedAt
) {
}
