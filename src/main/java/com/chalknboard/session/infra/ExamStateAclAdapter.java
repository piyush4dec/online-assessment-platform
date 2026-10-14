package com.chalknboard.session.infra;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.ExamRuntimeConfig;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.Status;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.session.domain.ExamRunState;
import com.chalknboard.session.domain.ExamStatePort;
import com.chalknboard.session.domain.SessionExamConfig;
import com.chalknboard.shared.domain.BusinessRuleException;
import java.util.Optional;
import java.util.UUID;

/**
 * ACL adapter over the exam context. Hot-path reads prefer the Redis state cache; config and the
 * fallback state read go through the tenant-free {@link ExamQueryPort} runtime view. It must not read
 * through the exam orchestrator ({@code GetExamUseCase}): that would recreate the
 * exam → session → exam cycle.
 */
class ExamStateAclAdapter implements ExamStatePort {

    private final ExamQueryPort exams;
    private final ExamStateCache cache;

    ExamStateAclAdapter(ExamQueryPort exams, ExamStateCache cache) {
        this.exams = exams;
        this.cache = cache;
    }

    @Override
    public ExamRunState getCurrentState(UUID examId) {
        Optional<Status> cached = cache.getState(examId);
        Status state = cached.orElseGet(() -> exams.runtimeView(examId).status());
        return toRunState(state);
    }

    @Override
    public SessionExamConfig getConfig(UUID examId) {
        ExamRuntimeConfig config = exams.runtimeView(examId).config();
        return new SessionExamConfig(
                config.umbrellaDurationSecs(),
                config.defaultQuestionSecs(),
                config.randomizeQuestions(),
                config.randomizeOptions(),
                config.maxRecoveryAttempts(),
                config.graceWindowSecs(),
                config.disconnectTimeoutSecs(),
                config.timerMode());
    }

    @Override
    public void requireLive(UUID examId) {
        if (getCurrentState(examId) != ExamRunState.LIVE) {
            throw new BusinessRuleException("EXAM_NOT_LIVE", "Exam is not currently open");
        }
    }

    @Override
    public Optional<Long> getPausedAt(UUID examId) {
        return cache.getPausedAt(examId);
    }

    private static ExamRunState toRunState(Status state) {
        return ExamRunState.valueOf(state.name());
    }
}
