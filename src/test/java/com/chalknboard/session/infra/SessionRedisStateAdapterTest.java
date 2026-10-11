package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.session.domain.SessionRedisState;
import com.chalknboard.session.domain.SessionStatus;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

class SessionRedisStateAdapterTest {

    private final UUID candidate = UUID.randomUUID();
    private final UUID exam = UUID.randomUUID();
    private final UUID session = UUID.randomUUID();
    private final String key = "session:" + candidate + ":" + exam;

    @SuppressWarnings("unchecked")
    private final HashOperations<String, Object, Object> hash = mock(HashOperations.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final SessionRedisStateAdapter adapter = new SessionRedisStateAdapter(redis);

    @BeforeEach
    void setUp() {
        when(redis.opsForHash()).thenReturn(hash);
    }

    @Test
    void saveWritesEveryFieldAndAppliesTheTtl() {
        SessionRedisState state = new SessionRedisState(session, candidate, exam,
                SessionStatus.IN_PROGRESS, 2, 500_000, 1_000);

        adapter.save(candidate, exam, state, 900);

        verify(hash).putAll(eq(key), any(Map.class));
        verify(redis).expire(key, Duration.ofSeconds(900));
    }

    @Test
    void findIsEmptyWhenTheHashIsMissing() {
        when(hash.entries(key)).thenReturn(Map.of());

        assertThat(adapter.find(candidate, exam)).isEmpty();
    }

    @Test
    void findReconstructsTheState() {
        Map<Object, Object> fields = new HashMap<>();
        fields.put("sessionId", session.toString());
        fields.put("candidateId", candidate.toString());
        fields.put("examId", exam.toString());
        fields.put("status", "DISCONNECTED");
        fields.put("currentQuestionIdx", "3");
        fields.put("remainingMs", "120000");
        fields.put("startedAtMs", "5000");
        when(hash.entries(key)).thenReturn(fields);

        SessionRedisState state = adapter.find(candidate, exam).orElseThrow();

        assertThat(state.sessionId()).isEqualTo(session);
        assertThat(state.status()).isEqualTo(SessionStatus.DISCONNECTED);
        assertThat(state.currentQuestionIdx()).isEqualTo(3);
        assertThat(state.remainingMs()).isEqualTo(120_000);
        assertThat(state.startedAtMs()).isEqualTo(5_000);
    }

    @Test
    void updateIndexAndTimerWriteSingleFields() {
        adapter.updateIndex(candidate, exam, 4);
        adapter.updateTimer(candidate, exam, 42_000);

        verify(hash).put(key, "currentQuestionIdx", "4");
        verify(hash).put(key, "remainingMs", "42000");
    }

    @Test
    void shiftStartedAtMovesTheEpochForward() {
        when(hash.get(key, "startedAtMs")).thenReturn("1000");

        adapter.shiftStartedAt(candidate, exam, 5_000);

        verify(hash).put(key, "startedAtMs", "6000");
    }

    @Test
    void shiftStartedAtIsANoOpWithoutAnExistingEntry() {
        when(hash.get(key, "startedAtMs")).thenReturn(null);

        adapter.shiftStartedAt(candidate, exam, 5_000);

        verify(hash, org.mockito.Mockito.never()).put(eq(key), eq("startedAtMs"), any());
    }

    @Test
    void deleteAndExistsDelegateToRedis() {
        when(redis.hasKey(key)).thenReturn(true);

        adapter.delete(candidate, exam);
        boolean present = adapter.exists(candidate, exam);

        verify(redis).delete(key);
        assertThat(present).isTrue();
    }
}
