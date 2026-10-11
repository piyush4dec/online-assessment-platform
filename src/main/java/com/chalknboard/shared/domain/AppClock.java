package com.chalknboard.shared.domain;

import java.time.Clock;
import java.time.Instant;

/** Injectable server clock. All timer logic reads time from here so tests can pin it. */
public class AppClock {

    private final Clock clock;

    public AppClock(Clock clock) {
        this.clock = clock;
    }

    public Instant now() {
        return clock.instant();
    }

    public long nowEpochMs() {
        return now().toEpochMilli();
    }
}
