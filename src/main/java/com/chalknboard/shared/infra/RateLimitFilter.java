package com.chalknboard.shared.infra;

import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.MetricsRecorder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Fixed one-minute window counters in Redis (INCR + EXPIRE). Keys:
 * {@code rate:login:{ip}} (login), {@code rate:submit:{candidateId}} (answer submission),
 * {@code rate:api:{ip}} (everything else). Exceeding a limit yields 429 with Retry-After.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    static final Duration WINDOW = Duration.ofMinutes(1);

    public record Limits(int login, int submit, int api) {
    }

    private final StringRedisTemplate redis;
    private final Limits limits;
    private final MetricsRecorder metrics;

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    public RateLimitFilter(StringRedisTemplate redis, Limits limits, MetricsRecorder metrics) {
        this.redis = redis;
        this.limits = limits;
        this.metrics = metrics;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        String ip = request.getRemoteAddr();

        if ("POST".equalsIgnoreCase(request.getMethod()) && uri.equals("/api/v1/auth/login")) {
            if (exceeded("rate:login:" + ip, limits.login())) {
                reject(response, uri);
                return;
            }
        } else if ("POST".equalsIgnoreCase(request.getMethod()) && RequestPaths.isSubmitAnswer(uri)) {
            String candidateKey = candidateKey(ip);
            if (exceeded("rate:submit:" + candidateKey, limits.submit())) {
                reject(response, uri);
                return;
            }
        }

        if (exceeded("rate:api:" + ip, limits.api())) {
            reject(response, uri);
            return;
        }
        chain.doFilter(request, response);
    }

    private String candidateKey(String ip) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal principal) {
            return principal.subjectId().toString();
        }
        return ip;
    }

    private boolean exceeded(String key, int limit) {
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redis.expire(key, WINDOW);
        }
        return count != null && count > limit;
    }

    private void reject(HttpServletResponse response, String uri) throws IOException {
        log.warn("Rate limit exceeded uri={}", uri);
        metrics.rateLimitRejected();
        response.setHeader("Retry-After", String.valueOf(WINDOW.toSeconds()));
        HttpErrors.write(response, 429, "RATE_LIMIT_EXCEEDED", "Too many requests");
    }
}
