package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.session.domain.ExamRunState;
import com.chalknboard.session.domain.SessionExamConfig;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamStateAclAdapterTest {

    private static final UUID EXAM = UUID.randomUUID();
    private static final ExamConfig CONFIG = new ExamConfig(
            600, 45, BigDecimal.ONE, true, false, true, false, true, 3, 900, 60, true);

    private final FakeExams exams = new FakeExams();
    private final ExamStateCache cache = mock(ExamStateCache.class);
    private final ExamStateAclAdapter adapter = new ExamStateAclAdapter(exams, cache);

    @Test
    void currentStatePrefersTheRedisCache() {
        when(cache.getState(EXAM)).thenReturn(Optional.of(ExamState.PAUSED));

        assertThat(adapter.getCurrentState(EXAM)).isEqualTo(ExamRunState.PAUSED);
    }

    @Test
    void currentStateFallsBackToTheDatabase() {
        when(cache.getState(EXAM)).thenReturn(Optional.empty());
        exams.response = response("LIVE");

        assertThat(adapter.getCurrentState(EXAM)).isEqualTo(ExamRunState.LIVE);
    }

    @Test
    void configIsMappedToTheSessionLocalRecord() {
        exams.response = response("LIVE");

        SessionExamConfig mapped = adapter.getConfig(EXAM);

        assertThat(mapped.umbrellaDurationSecs()).isEqualTo(600);
        assertThat(mapped.defaultQuestionSecs()).isEqualTo(45);
        assertThat(mapped.randomizeQuestions()).isTrue();
        assertThat(mapped.maxRecoveryAttempts()).isEqualTo(3);
        assertThat(mapped.graceWindowSecs()).isEqualTo(900);
    }

    @Test
    void requireLiveAcceptsOnlyLiveExams() {
        when(cache.getState(EXAM)).thenReturn(Optional.of(ExamState.LIVE));
        adapter.requireLive(EXAM);

        when(cache.getState(EXAM)).thenReturn(Optional.of(ExamState.COMPLETED));
        assertThatThrownBy(() -> adapter.requireLive(EXAM))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("EXAM_NOT_LIVE"));
    }

    @Test
    void pausedAtIsDelegatedToTheCache() {
        when(cache.getPausedAt(EXAM)).thenReturn(Optional.of(123L));

        assertThat(adapter.getPausedAt(EXAM)).contains(123L);
    }

    private static ExamResponse response(String status) {
        return new ExamResponse(EXAM, "Midterm", "MULTIPLE_CHOICE", status, "instructions",
                null, null, CONFIG, 10, 5);
    }

    static class FakeExams implements GetExamUseCase {

        ExamResponse response;

        @Override
        public ExamResponse get(UUID examId) {
            return response;
        }

        @Override
        public List<ExamResponse> list(ExamState statusFilter) {
            return List.of();
        }

        @Override
        public ExamResponse getForRuntime(UUID examId) {
            if (response == null) {
                throw new ResourceNotFoundException("Exam", examId);
            }
            return response;
        }
    }
}
