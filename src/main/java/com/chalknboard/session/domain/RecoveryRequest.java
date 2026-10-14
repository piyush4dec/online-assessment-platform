package com.chalknboard.session.domain;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A candidate's request to resume a locked session. An admin approves it, which mints a one-shot
 * recovery token that is emailed to the candidate.
 */
public class RecoveryRequest {

    private final UUID id;
    private final UUID sessionId;
    private final Instant requestedAt;
    @Nullable private final Instant approvedAt;
    @Nullable private final UUID approvedBy;
    @Nullable private final String recoveryToken;
    @Nullable private final Instant tokenUsedAt;
    private final int attemptNumber;

    private RecoveryRequest(UUID id, UUID sessionId, Instant requestedAt, @Nullable Instant approvedAt,
                            @Nullable UUID approvedBy,
                            @Nullable String recoveryToken, @Nullable Instant tokenUsedAt, int attemptNumber) {
        this.id = Objects.requireNonNull(id);
        this.sessionId = Objects.requireNonNull(sessionId);
        this.requestedAt = Objects.requireNonNull(requestedAt);
        this.approvedAt = approvedAt;
        this.approvedBy = approvedBy;
        this.recoveryToken = recoveryToken;
        this.tokenUsedAt = tokenUsedAt;
        this.attemptNumber = attemptNumber;
    }

    /** Opens an unapproved request awaiting an admin decision. */
    public static RecoveryRequest request(UUID sessionId, int attemptNumber, Instant now) {
        return new RecoveryRequest(UUID.randomUUID(), sessionId, now, null, null, null, null, attemptNumber);
    }

    /** An admin decision that immediately approves the request and mints its recovery token. */
    public static RecoveryRequest approve(UUID sessionId, UUID adminId, String rawToken, int attemptNumber,
                                          Instant now) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BusinessRuleException("RECOVERY_TOKEN_REQUIRED");
        }
        return new RecoveryRequest(UUID.randomUUID(), sessionId, now, now, Objects.requireNonNull(adminId),
                rawToken, null, attemptNumber);
    }

    /** Rebuilds the request from persisted state. Intended for infrastructure mappers only. */
    public static RecoveryRequest reconstitute(UUID id, UUID sessionId, Instant requestedAt,
                                               @Nullable Instant approvedAt,
                                               @Nullable UUID approvedBy, @Nullable String recoveryToken,
                                               @Nullable Instant tokenUsedAt,
                                               int attemptNumber) {
        return new RecoveryRequest(id, sessionId, requestedAt, approvedAt, approvedBy, recoveryToken,
                tokenUsedAt, attemptNumber);
    }

    public boolean isApproved() {
        return approvedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public @Nullable Instant getApprovedAt() {
        return approvedAt;
    }

    public @Nullable UUID getApprovedBy() {
        return approvedBy;
    }

    public @Nullable String getRecoveryToken() {
        return recoveryToken;
    }

    public @Nullable Instant getTokenUsedAt() {
        return tokenUsedAt;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }
}
