package com.chalknboard.auth.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One-time password reset credential. Only the SHA-256 hash is persisted; the raw token travels
 * once, by email, and is never stored.
 */
public record PasswordResetToken(String tokenHash, UUID userId, Instant expiresAt, @Nullable Instant usedAt) {

    static final Duration TTL = Duration.ofHours(1);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** The raw token (to be emailed) paired with the persistable record that stores its hash. */
    public record Issued(String rawToken, PasswordResetToken token) {
    }

    public static Issued issue(UUID userId, Instant now) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return new Issued(raw, new PasswordResetToken(hash(raw), userId, now.plus(TTL), null));
    }

    public static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public boolean isValid(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    public PasswordResetToken markUsed(Instant now) {
        return new PasswordResetToken(tokenHash, userId, expiresAt, now);
    }
}
