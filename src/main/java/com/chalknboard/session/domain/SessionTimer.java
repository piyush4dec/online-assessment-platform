package com.chalknboard.session.domain;

import com.chalknboard.shared.domain.BusinessRuleException;

/**
 * The umbrella (whole-exam) countdown. Immutable, so every operation returns a new instance and the
 * remaining time is a pure function of {@code umbrellaRemainingMs} and {@code startedAtMs}.
 */
public record SessionTimer(long umbrellaRemainingMs, long startedAtMs) {

    public SessionTimer {
        if (umbrellaRemainingMs < 0) {
            throw new BusinessRuleException("NEGATIVE_UMBRELLA_TIME");
        }
    }

    public long computeRemaining(long serverNowMs) {
        return Math.max(0, umbrellaRemainingMs - (serverNowMs - startedAtMs));
    }

    public boolean isExpired(long serverNowMs) {
        return computeRemaining(serverNowMs) <= 0;
    }

    /** Called on resume after an admin pause: shifts the epoch forward so remaining time is unchanged. */
    public SessionTimer shiftForResume(long pauseElapsedMs) {
        return new SessionTimer(umbrellaRemainingMs, startedAtMs + pauseElapsedMs);
    }

    /** Freezes the currently-remaining time as the new ceiling, anchored at {@code serverNowMs}. */
    public SessionTimer snapshotAt(long serverNowMs) {
        return new SessionTimer(computeRemaining(serverNowMs), serverNowMs);
    }
}
