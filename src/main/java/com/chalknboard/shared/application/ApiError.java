package com.chalknboard.shared.application;

import java.time.Instant;

/** Standard error envelope: {"error": {code, message, timestamp, traceId}} (HLD §12.2). */
public record ApiError(Body error) {

    public record Body(String code, String message, Instant timestamp, String traceId) {
    }

    public static ApiError of(String code, String message, String traceId) {
        return new ApiError(new Body(code, message, Instant.now(), traceId));
    }
}
