package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.session.domain.RecoveryRequest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecoveryRequestMapperTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    @Test
    void roundTripPreservesAnApprovedRequest() {
        UUID session = UUID.randomUUID();
        UUID admin = UUID.randomUUID();
        RecoveryRequest request = RecoveryRequest.approve(session, admin, "tok-9", 2, NOW);

        RecoveryRequest mapped = RecoveryRequestMapper.toDomain(RecoveryRequestMapper.toEntity(request));

        assertThat(mapped.getId()).isEqualTo(request.getId());
        assertThat(mapped.getSessionId()).isEqualTo(session);
        assertThat(mapped.getApprovedBy()).isEqualTo(admin);
        assertThat(mapped.getRecoveryToken()).isEqualTo("tok-9");
        assertThat(mapped.getAttemptNumber()).isEqualTo(2);
        assertThat(mapped.getRequestedAt()).isEqualTo(NOW);
        assertThat(mapped.getApprovedAt()).isEqualTo(NOW);
    }

    @Test
    void roundTripPreservesAPendingRequest() {
        RecoveryRequest request = RecoveryRequest.request(UUID.randomUUID(), 1, NOW);

        RecoveryRequest mapped = RecoveryRequestMapper.toDomain(RecoveryRequestMapper.toEntity(request));

        assertThat(mapped.isApproved()).isFalse();
        assertThat(mapped.getRecoveryToken()).isNull();
    }
}
