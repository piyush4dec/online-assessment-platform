package com.chalknboard.shared.domain;

import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A signature-verified, unexpired token. Callers decide what its claims mean. */
public record VerifiedToken(String subject, String jti, Map<String, Object> claims) {

    public UUID subjectAsUuid() {
        return UUID.fromString(subject);
    }

    public @Nullable String claimAsString(String name) {
        Object value = claims.get(name);
        return value == null ? null : value.toString();
    }

    public @Nullable UUID claimAsUuid(String name) {
        String value = claimAsString(name);
        return value == null ? null : UUID.fromString(value);
    }
}
