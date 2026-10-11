package com.chalknboard.session.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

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
    private Instant approvedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "recovery_token", unique = true)
    private String recoveryToken;

    @Column(name = "token_used_at")
    private Instant tokenUsedAt;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    protected RecoveryRequestEntity() {
    }

    RecoveryRequestEntity(UUID id, UUID sessionId, Instant requestedAt, Instant approvedAt, UUID approvedBy,
                          String recoveryToken, Instant tokenUsedAt, int attemptNumber) {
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

    Instant getApprovedAt() {
        return approvedAt;
    }

    UUID getApprovedBy() {
        return approvedBy;
    }

    String getRecoveryToken() {
        return recoveryToken;
    }

    Instant getTokenUsedAt() {
        return tokenUsedAt;
    }

    int getAttemptNumber() {
        return attemptNumber;
    }
}
