package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @AfterEach
    void cleanup() {
        MDC.clear();
    }

    @Test
    void honoursIncomingRequestIdHeader() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/exams");
        request.addHeader("X-Request-Id", "caller-trace-123");
        String[] seenInChain = new String[1];
        FilterChain capturing = (req, res) -> seenInChain[0] = MDC.get("traceId");

        filter.doFilter(request, new MockHttpServletResponse(), capturing);

        assertThat(seenInChain[0]).isEqualTo("caller-trace-123");
        assertThat(MDC.get("traceId")).as("MDC cleared after request").isNull();
    }

    @Test
    void generatesTraceIdWhenHeaderAbsent() throws Exception {
        var request = new MockHttpServletRequest("GET", "/actuator/health");
        String[] seenInChain = new String[1];
        FilterChain capturing = (req, res) -> seenInChain[0] = MDC.get("traceId");

        filter.doFilter(request, new MockHttpServletResponse(), capturing);

        assertThat(seenInChain[0]).isNotBlank();
        assertThat(MDC.get("traceId")).as("MDC cleared after request").isNull();
    }

    @Test
    void clearsTraceIdEvenWhenChainThrows() throws Exception {
        FilterChain failing = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        try {
            filter.doFilter(new MockHttpServletRequest("GET", "/x"),
                    new MockHttpServletResponse(), failing);
        } catch (IllegalStateException expected) {
            // expected
        }

        assertThat(MDC.get("traceId")).isNull();
    }

    @Test
    void filterErrorBodyReusesRequestTraceId() throws Exception {
        MDC.put("traceId", "req-abc");

        assertThat(HttpErrors.traceId()).isEqualTo("req-abc");
    }

    @Test
    void filterErrorBodyFallsBackToRandomIdWithoutRequestScope() {
        assertThat(HttpErrors.traceId()).isNotBlank();
    }
}
