package com.chalknboard.result.infra;

import com.chalknboard.result.domain.ReportLock;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Redis SETNX idempotency lock ({@code report:lock:{jobId}}). */
class RedisReportLock implements ReportLock {

    private static final Duration TTL = Duration.ofHours(1);

    private final StringRedisTemplate redis;

    RedisReportLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean tryAcquire(String key) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, "1", TTL));
    }
}
