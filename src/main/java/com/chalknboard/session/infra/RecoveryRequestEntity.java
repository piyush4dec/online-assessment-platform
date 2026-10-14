package com.chalknboard.session.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** JPA mapping for {@code recovery_requests}. */
@Entity
@Table(name = "recovery_requests")
class RecoveryRequestEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "approved_at")
    @Nullable
    private Instant approvedAt;

    @Column(name = "approved_by")
    @Nullable
    private UUID approvedBy;

    @Column(name = "recovery_token", unique = true)
    @Nullable
    private String recoveryToken;

    @Column(name = "token_used_at")
    @Nullable
    private Instant tokenUsedAt;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @SuppressWarnings("NullAway")
    protected RecoveryRequestEntity() {
    }

    RecoveryRequestEntity(UUID id, UUID sessionId, Instant requestedAt, @Nullable Instant approvedAt,
                          @Nullable UUID approvedBy,
                          @Nullable String recoveryToken, @Nullable Instant tokenUsedAt, int attemptNumber) {
        this.id = id;
        this.sessionId = sessionId;
        this.requestedAt = requestedAt;
        this.approvedAt = approvedAt;
        this.approvedBy = approvedBy;
        this.recoveryToken = recoveryToken;
        this.tokenUsedAt = tokenUsedAt;
        this.attemptNumber = attemptNumber;
    }

    UUID getId() {
        return id;
    }

    UUID getSessionId() {
        return sessionId;
    }

    Instant getRequestedAt() {
        return requestedAt;
    }

    @Nullable Instant getApprovedAt() {
        return approvedAt;
    }

    @Nullable UUID getApprovedBy() {
        return approvedBy;
    }

    @Nullable String getRecoveryToken() {
        return recoveryToken;
    }

    @Nullable Instant getTokenUsedAt() {
        return tokenUsedAt;
    }

    int getAttemptNumber() {
        return attemptNumber;
    }
}
