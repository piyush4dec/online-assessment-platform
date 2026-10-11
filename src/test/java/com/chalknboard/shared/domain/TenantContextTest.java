package com.chalknboard.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TenantContextTest {

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void storesAndReturnsTenantForCurrentThread() {
        UUID id = UUID.randomUUID();
        TenantContext.set(id);

        assertThat(TenantContext.get()).isEqualTo(id);
        assertThat(TenantContext.require()).isEqualTo(id);
    }

    @Test
    void requireFailsWhenNotSet() {
        assertThat(TenantContext.get()).isNull();
        assertThatThrownBy(TenantContext::require)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not set");
    }

    @Test
    void clearRemovesTenant() {
        TenantContext.set(UUID.randomUUID());
        TenantContext.clear();

        assertThat(TenantContext.get()).isNull();
    }

    @Test
    void isolatedBetweenThreads() throws InterruptedException {
        UUID mainTenant = UUID.randomUUID();
        TenantContext.set(mainTenant);
        UUID[] seenInOtherThread = new UUID[1];

        Thread other = new Thread(() -> seenInOtherThread[0] = TenantContext.get());
        other.start();
        other.join();

        assertThat(seenInOtherThread[0]).isNull();
        assertThat(TenantContext.get()).isEqualTo(mainTenant);
    }
}
