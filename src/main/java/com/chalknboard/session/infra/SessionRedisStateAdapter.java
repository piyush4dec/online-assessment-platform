package com.chalknboard.session.infra;

import com.chalknboard.session.domain.SessionRedisState;
import com.chalknboard.session.domain.SessionStateStore;
import com.chalknboard.session.domain.SessionStatus;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis hash backing the answer hot path ({@code session:{candidateId}:{examId}}, HLD §7.1). This is
 * a cache: the database remains authoritative and a missing key means the grace window has lapsed.
 */
class SessionRedisStateAdapter implements SessionStateStore {

    private static final String PREFIX = "session:";
    private static final String SESSION_ID = "sessionId";
    private static final String CANDIDATE_ID = "candidateId";
    private static final String EXAM_ID = "examId";
    private static final String STATUS = "status";
    private static final String INDEX = "currentQuestionIdx";
    private static final String REMAINING_MS = "remainingMs";
    private static final String STARTED_AT_MS = "startedAtMs";

    private final StringRedisTemplate redis;

    SessionRedisStateAdapter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void save(UUID candidateId, UUID examId, SessionRedisState state, long ttlSecs) {
        String key = key(candidateId, examId);
        Map<String, String> fields = new HashMap<>();
        fields.put(SESSION_ID, state.sessionId().toString());
        fields.put(CANDIDATE_ID, state.candidateId().toString());
        fields.put(EXAM_ID, state.examId().toString());
        fields.put(STATUS, state.status().name());
        fields.put(INDEX, Integer.toString(state.currentQuestionIdx()));
        fields.put(REMAINING_MS, Long.toString(state.remainingMs()));
        fields.put(STARTED_AT_MS, Long.toString(state.startedAtMs()));
        redis.opsForHash().putAll(key, fields);
        redis.expire(key, Duration.ofSeconds(ttlSecs));
    }

    @Override
    public Optional<SessionRedisState> find(UUID candidateId, UUID examId) {
        Map<Object, Object> fields = redis.opsForHash().entries(key(candidateId, examId));
        if (fields.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new SessionRedisState(
                UUID.fromString((String) fields.get(SESSION_ID)),
                UUID.fromString((String) fields.get(CANDIDATE_ID)),
                UUID.fromString((String) fields.get(EXAM_ID)),
                SessionStatus.valueOf((String) fields.get(STATUS)),
                Integer.parseInt((String) fields.get(INDEX)),
                Long.parseLong((String) fields.get(REMAINING_MS)),
                Long.parseLong((String) fields.get(STARTED_AT_MS))));
    }

    @Override
    public void updateIndex(UUID candidateId, UUID examId, int index) {
        redis.opsForHash().put(key(candidateId, examId), INDEX, Integer.toString(index));
    }

    @Override
    public void updateTimer(UUID candidateId, UUID examId, long remainingMs) {
        redis.opsForHash().put(key(candidateId, examId), REMAINING_MS, Long.toString(remainingMs));
    }

    @Override
    public void shiftStartedAt(UUID candidateId, UUID examId, long elapsedMs) {
        String key = key(candidateId, examId);
        Object current = redis.opsForHash().get(key, STARTED_AT_MS);
        if (current != null) {
            redis.opsForHash().put(key, STARTED_AT_MS, Long.toString(Long.parseLong((String) current) + elapsedMs));
        }
    }

    @Override
    public void setTtl(UUID candidateId, UUID examId, long seconds) {
        redis.expire(key(candidateId, examId), Duration.ofSeconds(seconds));
    }

    @Override
    public void delete(UUID candidateId, UUID examId) {
        redis.delete(key(candidateId, examId));
    }

    @Override
    public boolean exists(UUID candidateId, UUID examId) {
        return Boolean.TRUE.equals(redis.hasKey(key(candidateId, examId)));
    }

    private static String key(UUID candidateId, UUID examId) {
        return PREFIX + candidateId + ":" + examId;
    }
}
