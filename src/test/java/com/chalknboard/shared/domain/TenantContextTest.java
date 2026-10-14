package com.chalknboard.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TenantContextTest {

    @Test
    void bindsTenantForTheExtentOfTheScope() {
        UUID id = UUID.randomUUID();
        UUID[] seen = new UUID[2];

        TenantContext.runAs(id, () -> {
            seen[0] = TenantContext.get();
            seen[1] = TenantContext.require();
        });

        assertThat(seen[0]).isEqualTo(id);
        assertThat(seen[1]).isEqualTo(id);
        assertThat(TenantContext.get()).as("binding ends when the scope exits").isNull();
    }

    @Test
    void requireFailsWhenUnbound() {
        assertThat(TenantContext.get()).isNull();
        assertThatThrownBy(TenantContext::require)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not set");
    }

    @Test
    void rebindingShadowsWithinTheNestedScopeOnly() {
        UUID outer = UUID.randomUUID();
        UUID inner = UUID.randomUUID();
        UUID[] seen = new UUID[2];

        TenantContext.runAs(outer, () -> {
            TenantContext.runAs(inner, () -> seen[0] = TenantContext.require());
            seen[1] = TenantContext.require();
        });

        assertThat(seen[0]).isEqualTo(inner);
        assertThat(seen[1]).isEqualTo(outer);
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    void checkedExceptionsPropagateUnwrapped() {
        var failure = new java.io.IOException("boom");

        assertThatThrownBy(() -> TenantContext.runAs(UUID.randomUUID(), () -> {
            throw failure;
        })).isSameAs(failure);
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    void isolatedBetweenThreads() throws InterruptedException {
        UUID mainTenant = UUID.randomUUID();
        UUID[] seenInOtherThread = new UUID[1];

        TenantContext.runAs(mainTenant, () -> {
            Thread other = new Thread(() -> seenInOtherThread[0] = TenantContext.get());
            other.start();
            try {
                other.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            assertThat(TenantContext.get()).isEqualTo(mainTenant);
        });

        assertThat(seenInOtherThread[0]).isNull();
        assertThat(TenantContext.get()).isNull();
    }
}
