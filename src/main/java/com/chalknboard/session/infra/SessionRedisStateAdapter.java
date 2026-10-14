package com.chalknboard.session.infra;

import com.chalknboard.session.domain.SessionRedisState;
import com.chalknboard.session.domain.SessionStateStore;
import com.chalknboard.session.domain.SessionStatus;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis hash backing the answer hot path ({@code session:{candidateId}:{examId}}, HLD §7.1). This is
 * a cache: the database remains authoritative and a missing key means the grace window has lapsed.
 */
class SessionRedisStateAdapter implements SessionStateStore {

    private static final String PREFIX = "session:";
    private static final String QUESTION_IDS_PREFIX = "exam:";
    private static final String QUESTION_IDS_SUFFIX = ":question-ids";
    private static final String ANSWERED_SUFFIX = ":answered";
    private static final String SKIPPED_SUFFIX = ":skipped";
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
                UUID.fromString(java.util.Objects.requireNonNull((String) fields.get(SESSION_ID), "missing Redis field: sessionId")),
                UUID.fromString(java.util.Objects.requireNonNull((String) fields.get(CANDIDATE_ID), "missing Redis field: candidateId")),
                UUID.fromString(java.util.Objects.requireNonNull((String) fields.get(EXAM_ID), "missing Redis field: examId")),
                SessionStatus.valueOf(java.util.Objects.requireNonNull((String) fields.get(STATUS), "missing Redis field: status")),
                Integer.parseInt(java.util.Objects.requireNonNull((String) fields.get(INDEX), "missing Redis field: index")),
                Long.parseLong(java.util.Objects.requireNonNull((String) fields.get(REMAINING_MS), "missing Redis field: remainingMs")),
                Long.parseLong(java.util.Objects.requireNonNull((String) fields.get(STARTED_AT_MS), "missing Redis field: startedAtMs"))));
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
        redis.delete(java.util.List.of(
                key(candidateId, examId),
                key(candidateId, examId) + ANSWERED_SUFFIX,
                key(candidateId, examId) + SKIPPED_SUFFIX));
    }

    @Override
    public void addAnswered(UUID candidateId, UUID examId, UUID questionId) {
        redis.opsForSet().add(key(candidateId, examId) + ANSWERED_SUFFIX, questionId.toString());
    }

    @Override
    public void addSkipped(UUID candidateId, UUID examId, UUID questionId) {
        redis.opsForSet().add(key(candidateId, examId) + SKIPPED_SUFFIX, questionId.toString());
    }

    @Override
    public Set<UUID> answeredIds(UUID candidateId, UUID examId) {
        return readSet(key(candidateId, examId) + ANSWERED_SUFFIX);
    }

    @Override
    public Set<UUID> skippedIds(UUID candidateId, UUID examId) {
        return readSet(key(candidateId, examId) + SKIPPED_SUFFIX);
    }

    private Set<UUID> readSet(String key) {
        Set<String> values = redis.opsForSet().members(key);
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        return values.stream().map(UUID::fromString).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean exists(UUID candidateId, UUID examId) {
        return Boolean.TRUE.equals(redis.hasKey(key(candidateId, examId)));
    }

    @Override
    public void saveQuestionIds(UUID examId, List<UUID> ids, long ttlSecs) {
        String key = questionIdsKey(examId);
        redis.delete(key);
        if (!ids.isEmpty()) {
            redis.opsForList().rightPushAll(key, ids.stream().map(UUID::toString).toList());
        }
        redis.expire(key, Duration.ofSeconds(ttlSecs));
    }

    @Override
    public List<UUID> findQuestionIds(UUID examId) {
        List<String> values = redis.opsForList().range(questionIdsKey(examId), 0, -1);
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream().map(UUID::fromString).toList();
    }

    @Override
    public void deleteQuestionIds(UUID examId) {
        redis.delete(questionIdsKey(examId));
    }

    private static String key(UUID candidateId, UUID examId) {
        return PREFIX + candidateId + ":" + examId;
    }

    private static String questionIdsKey(UUID examId) {
        return QUESTION_IDS_PREFIX + examId + QUESTION_IDS_SUFFIX;
    }
}
