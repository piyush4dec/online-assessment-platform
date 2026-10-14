package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.ExamRuntimeConfig;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.Status;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.session.domain.ExamRunState;
import com.chalknboard.session.domain.SessionExamConfig;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamStateAclAdapterTest {

    private static final UUID EXAM = UUID.randomUUID();
    private static final ExamRuntimeConfig CONFIG = new ExamRuntimeConfig(
            600, 45, BigDecimal.ONE, true, false, true, false, true, 3, 900, 60, true, false,
            com.chalknboard.shared.domain.TimerMode.QUESTION);

    private final FakeExams exams = new FakeExams();
    private final ExamStateCache cache = mock(ExamStateCache.class);
    private final ExamStateAclAdapter adapter = new ExamStateAclAdapter(exams, cache);

    @Test
    void currentStatePrefersTheRedisCache() {
        when(cache.getState(EXAM)).thenReturn(Optional.of(Status.PAUSED));

        assertThat(adapter.getCurrentState(EXAM)).isEqualTo(ExamRunState.PAUSED);
    }

    @Test
    void currentStateFallsBackToTheDatabase() {
        when(cache.getState(EXAM)).thenReturn(Optional.empty());
        exams.state = Status.LIVE;

        assertThat(adapter.getCurrentState(EXAM)).isEqualTo(ExamRunState.LIVE);
    }

    @Test
    void configIsMappedToTheSessionLocalRecord() {
        exams.state = Status.LIVE;

        SessionExamConfig mapped = adapter.getConfig(EXAM);

        assertThat(mapped.umbrellaDurationSecs()).isEqualTo(600);
        assertThat(mapped.defaultQuestionSecs()).isEqualTo(45);
        assertThat(mapped.randomizeQuestions()).isTrue();
        assertThat(mapped.maxRecoveryAttempts()).isEqualTo(3);
        assertThat(mapped.graceWindowSecs()).isEqualTo(900);
    }

    @Test
    void requireLiveAcceptsOnlyLiveExams() {
        when(cache.getState(EXAM)).thenReturn(Optional.of(Status.LIVE));
        adapter.requireLive(EXAM);

        when(cache.getState(EXAM)).thenReturn(Optional.of(Status.COMPLETED));
        assertThatThrownBy(() -> adapter.requireLive(EXAM))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("EXAM_NOT_LIVE"));
    }

    @Test
    void pausedAtIsDelegatedToTheCache() {
        when(cache.getPausedAt(EXAM)).thenReturn(Optional.of(123L));

        assertThat(adapter.getPausedAt(EXAM)).contains(123L);
    }

    static class FakeExams implements ExamQueryPort {

        Status state;
        ExamRuntimeConfig config = CONFIG;

        @Override
        public Optional<Status> statusForCurrentTenant(UUID examId) {
            return Optional.ofNullable(state);
        }

        @Override
        public ExamRuntimeView runtimeView(UUID examId) {
            if (state == null) {
                throw new ResourceNotFoundException("Exam", examId);
            }
            return new ExamRuntimeView(examId, "Midterm", state, config, null, null);
        }
    }
}
