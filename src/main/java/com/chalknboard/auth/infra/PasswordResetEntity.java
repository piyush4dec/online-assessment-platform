package com.chalknboard.auth.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Persistence shape of {@code PasswordResetToken}. Kept out of the domain so the domain stays pure. */
@Entity
@Table(name = "password_reset_tokens")
class PasswordResetEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, unique = true)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    @Nullable
    private Instant usedAt;

    @SuppressWarnings("NullAway")
    protected PasswordResetEntity() {
    }

    PasswordResetEntity(UUID id, UUID userId, String tokenHash, Instant expiresAt) {
        this.id = id;
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    UUID getUserId() {
        return userId;
    }

    String getTokenHash() {
        return tokenHash;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    @Nullable Instant getUsedAt() {
        return usedAt;
    }

    void setUsedAt(@Nullable Instant usedAt) {
        this.usedAt = usedAt;
    }
}
