package com.chalknboard.shared.infra;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/** Writes the standard error envelope directly from servlet filters (before MVC is reached). */
public final class HttpErrors {

    private HttpErrors() {
    }

    public static void write(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String json = "{\"error\":{\"code\":\"" + escape(code)
                + "\",\"message\":\"" + escape(message)
                + "\",\"timestamp\":\"" + Instant.now()
                + "\",\"traceId\":\"" + UUID.randomUUID().toString().substring(0, 8) + "\"}}";
        response.getWriter().write(json);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
