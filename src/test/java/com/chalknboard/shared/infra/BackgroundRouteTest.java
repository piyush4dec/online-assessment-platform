package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class BackgroundRouteTest {

    @AfterEach
    void cleanup() {
        assertThat(BackgroundRoute.isBackground()).isFalse();
    }

    @Test
    void defaultsToRequestRoute() {
        assertThat(BackgroundRoute.isBackground()).isFalse();
    }

    @Test
    void flagIsSetDuringWorkAndClearedAfter() {
        boolean[] seen = new boolean[1];
        BackgroundRoute.run(() -> seen[0] = BackgroundRoute.isBackground());

        assertThat(seen[0]).isTrue();
        assertThat(BackgroundRoute.isBackground()).isFalse();
    }

    @Test
    void flagIsClearedWhenWorkThrows() {
        assertThatThrownBy(() -> BackgroundRoute.run(() -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(BackgroundRoute.isBackground()).isFalse();
    }

    @Test
    void flagDoesNotLeakAcrossThreads() throws InterruptedException {
        BackgroundRoute.run(() -> assertThat(BackgroundRoute.isBackground()).isTrue());
        boolean[] seenInOther = new boolean[1];
        Thread other = new Thread(() -> seenInOther[0] = BackgroundRoute.isBackground());
        other.start();
        other.join();

        assertThat(seenInOther[0]).isFalse();
    }
}
