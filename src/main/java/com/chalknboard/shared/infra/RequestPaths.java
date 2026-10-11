package com.chalknboard.shared.infra;

import java.util.List;

/** Path classification shared by the filters. */
final class RequestPaths {

    /**
     * Endpoints that never need a tenant or a bearer token: health probes, actuator, and the
     * internal bootstrap API (guarded by a seed token and disabled unless explicitly enabled).
     */
    private static final List<String> INFRA_PREFIXES = List.of(
            "/api/v1/health", "/actuator", "/api/v1/internal/");

    /** Endpoints that accept anonymous callers (no bearer JWT is expected or validated). */
    private static final List<String> ANONYMOUS_PATHS = List.of(
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/request-password-reset",
            "/api/v1/auth/reset-password",
            "/api/v1/sessions/verify",
            "/api/v1/sessions/start");

    private RequestPaths() {
    }

    static boolean isInfrastructure(String uri) {
        return INFRA_PREFIXES.stream().anyMatch(uri::startsWith);
    }

    static boolean isAnonymous(String uri) {
        return isInfrastructure(uri) || ANONYMOUS_PATHS.contains(uri);
    }

    static boolean isSubmitAnswer(String uri) {
        return uri.startsWith("/api/v1/sessions/") && uri.endsWith("/answers");
    }
}
