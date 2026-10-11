package com.chalknboard.session.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecoveryRequestTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    @Test
    void requestStartsUnapproved() {
        RecoveryRequest request = RecoveryRequest.request(UUID.randomUUID(), 1, NOW);

        assertThat(request.isApproved()).isFalse();
        assertThat(request.getApprovedAt()).isNull();
        assertThat(request.getApprovedBy()).isNull();
        assertThat(request.getRecoveryToken()).isNull();
        assertThat(request.getAttemptNumber()).isEqualTo(1);
    }

    @Test
    void approveMintsTokenAndIsImmediatelyApproved() {
        UUID session = UUID.randomUUID();
        UUID admin = UUID.randomUUID();

        RecoveryRequest request = RecoveryRequest.approve(session, admin, "tok-1", 2, NOW);

        assertThat(request.isApproved()).isTrue();
        assertThat(request.getApprovedBy()).isEqualTo(admin);
        assertThat(request.getRecoveryToken()).isEqualTo("tok-1");
        assertThat(request.getApprovedAt()).isEqualTo(NOW);
        assertThat(request.getRequestedAt()).isEqualTo(NOW);
        assertThat(request.getSessionId()).isEqualTo(session);
    }

    @Test
    void approveRequiresAToken() {
        assertThatThrownBy(() -> RecoveryRequest.approve(UUID.randomUUID(), UUID.randomUUID(), "  ", 1, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("RECOVERY_TOKEN_REQUIRED"));
    }

    @Test
    void reconstitutePreservesState() {
        Instant requested = NOW.minusSeconds(60);
        RecoveryRequest request = RecoveryRequest.reconstitute(UUID.randomUUID(), UUID.randomUUID(),
                requested, NOW, UUID.randomUUID(), "tok", null, 3);

        assertThat(request.isApproved()).isTrue();
        assertThat(request.getRequestedAt()).isEqualTo(requested);
        assertThat(request.getAttemptNumber()).isEqualTo(3);
    }
}