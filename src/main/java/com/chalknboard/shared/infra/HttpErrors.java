package com.chalknboard.shared.infra;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.MDC;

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
                + "\",\"traceId\":\"" + escape(traceId()) + "\"}}";
        response.getWriter().write(json);
    }

    /** Prefers the request trace id from MDC so logs and the error body correlate. */
    static String traceId() {
        String fromMdc = MDC.get(RequestIdFilter.TRACE_ID_MDC_KEY);
        if (fromMdc != null && !fromMdc.isBlank()) {
            return fromMdc;
        }
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
