package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.domain.UserRole;
import jakarta.servlet.FilterChain;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class RateLimitFilterTest {

    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final FilterChain chain = mock(FilterChain.class);
    private final RateLimitFilter filter =
            new RateLimitFilter(redis, new RateLimitFilter.Limits(10, 60, 300), new MetricsRecorder() { });

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(values);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void allowsRequestWithinLimitAndSetsWindowOnFirstHit() throws Exception {
        when(values.increment("rate:api:10.0.0.1")).thenReturn(1L);
        when(values.increment("rate:login:10.0.0.1")).thenReturn(1L);
        var request = loginRequest("10.0.0.1");

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        verify(redis).expire("rate:login:10.0.0.1", Duration.ofMinutes(1));
        verify(chain).doFilter(any(), any());
    }

    @Test
    void loginOverLimitReturns429WithRetryAfter() throws Exception {
        when(values.increment("rate:login:10.0.0.9")).thenReturn(11L);
        var response = new MockHttpServletResponse();

        filter.doFilter(loginRequest("10.0.0.9"), response, chain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("60");
        assertThat(response.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void answerSubmissionIsLimitedPerCandidate() throws Exception {
        UUID candidateId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthPrincipal(candidateId, UserRole.CANDIDATE, UUID.randomUUID(),
                        "j", UUID.randomUUID(), UUID.randomUUID()), null));
        when(values.increment("rate:submit:" + candidateId)).thenReturn(61L);
        var request = new MockHttpServletRequest("POST", "/api/v1/sessions/abc/answers");
        request.setRemoteAddr("10.0.0.2");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(429);
        verify(values).increment("rate:submit:" + candidateId);
        verify(values, never()).increment("rate:api:10.0.0.2");
    }

    @Test
    void apiLimitAppliesToEveryOtherRequest() throws Exception {
        when(values.increment("rate:api:10.0.0.3")).thenReturn(301L);
        var request = new MockHttpServletRequest("GET", "/api/v1/exams");
        request.setRemoteAddr("10.0.0.3");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(429);
    }

    private static MockHttpServletRequest loginRequest(String ip) {
        var request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr(ip);
        return request;
    }
}
