package com.chalknboard.session.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;

class SessionTimerTest {

    @Test
    void remainingTimeCountsDownWithTheClock() {
        SessionTimer timer = new SessionTimer(60_000, 1_000);

        assertThat(timer.computeRemaining(1_000)).isEqualTo(60_000);
        assertThat(timer.computeRemaining(31_000)).isEqualTo(30_000);
    }

    @Test
    void remainingTimeNeverGoesNegative() {
        SessionTimer timer = new SessionTimer(60_000, 1_000);

        assertThat(timer.computeRemaining(100_000)).isZero();
    }

    @Test
    void expiryIsReachedAtTheDeadline() {
        SessionTimer timer = new SessionTimer(60_000, 1_000);

        assertThat(timer.isExpired(60_999)).isFalse();
        assertThat(timer.isExpired(61_000)).isTrue();
        assertThat(timer.isExpired(90_000)).isTrue();
    }

    @Test
    void shiftForResumePushesStartedAtForwardWithoutChangingTheCeiling() {
        SessionTimer timer = new SessionTimer(60_000, 1_000);

        SessionTimer shifted = timer.shiftForResume(5_000);

        assertThat(shifted.umbrellaRemainingMs()).isEqualTo(60_000);
        assertThat(shifted.startedAtMs()).isEqualTo(6_000);
        assertThat(shifted.computeRemaining(6_000)).isEqualTo(60_000);
    }

    @Test
    void snapshotFreezesRemainingAndReAnchorsTheClock() {
        SessionTimer timer = new SessionTimer(60_000, 1_000);

        SessionTimer snapshot = timer.snapshotAt(21_000);

        assertThat(snapshot.umbrellaRemainingMs()).isEqualTo(40_000);
        assertThat(snapshot.startedAtMs()).isEqualTo(21_000);
        assertThat(snapshot.computeRemaining(21_000)).isEqualTo(40_000);
    }

    @Test
    void negativeCeilingIsRejected() {
        assertThatThrownBy(() -> new SessionTimer(-1, 0))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("NEGATIVE_UMBRELLA_TIME"));
    }
}
