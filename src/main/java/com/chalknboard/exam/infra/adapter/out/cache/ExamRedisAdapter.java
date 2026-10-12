package com.chalknboard.exam.infra.adapter.out.cache;

import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Redis cache for exam state (60 s TTL, HLD §7.1) and the pause timestamp (no TTL). */
public class ExamRedisAdapter implements ExamStateCache {

    static final Duration STATE_TTL = Duration.ofSeconds(60);
    private static final String STATE_PREFIX = "exam:state:";
    private static final String PAUSE_PREFIX = "exam:pause:";

    private final StringRedisTemplate redis;

    public ExamRedisAdapter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void putState(UUID examId, ExamState state) {
        redis.opsForValue().set(STATE_PREFIX + examId, state.name(), STATE_TTL);
    }

    @Override
    public Optional<ExamState> getState(UUID examId) {
        return Optional.ofNullable(redis.opsForValue().get(STATE_PREFIX + examId)).map(ExamState::valueOf);
    }

    @Override
    public void putPausedAt(UUID examId, long epochMs) {
        redis.opsForValue().set(PAUSE_PREFIX + examId, Long.toString(epochMs));
    }

    @Override
    public Optional<Long> getPausedAt(UUID examId) {
        return Optional.ofNullable(redis.opsForValue().get(PAUSE_PREFIX + examId)).map(Long::parseLong);
    }

    @Override
    public void clearPausedAt(UUID examId) {
        redis.delete(PAUSE_PREFIX + examId);
    }
}
