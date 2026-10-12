package com.chalknboard.session.infra;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.session.domain.ExamRunState;
import com.chalknboard.session.domain.ExamStatePort;
import com.chalknboard.session.domain.SessionExamConfig;
import com.chalknboard.shared.domain.BusinessRuleException;
import java.util.Optional;
import java.util.UUID;

/**
 * ACL adapter over the exam context. Hot-path reads prefer the Redis state cache; config and the
 * fallback state read go through the tenant-free {@code getForRuntime} query.
 */
class ExamStateAclAdapter implements ExamStatePort {

    private final GetExamUseCase exams;
    private final ExamStateCache cache;

    ExamStateAclAdapter(GetExamUseCase exams, ExamStateCache cache) {
        this.exams = exams;
        this.cache = cache;
    }

        @Override
    public ExamRunState getCurrentState(UUID examId) {
        java.util.Optional<com.chalknboard.exam.domain.model.ExamState> opt = cache.getState(examId);
        com.chalknboard.exam.domain.model.ExamState st = opt.orElseGet(
                () -> com.chalknboard.exam.domain.model.ExamState.valueOf(exams.getForRuntime(examId).status()));
        return toRunState(st);
    }@Override
    public SessionExamConfig getConfig(UUID examId) {
        ExamConfig config = exams.getForRuntime(examId).config();
        return new SessionExamConfig(
                config.umbrellaDurationSecs(),
                config.defaultQuestionSecs(),
                config.randomizeQuestions(),
                config.randomizeOptions(),
                config.maxRecoveryAttempts(),
                config.graceWindowSecs(),
                config.disconnectTimeoutSecs());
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

    private static ExamRunState toRunState(com.chalknboard.exam.domain.model.ExamState state) {
        return switch (state) {
            case DRAFT, PUBLISHED, SCHEDULED, LIVE, PAUSED, COMPLETED, ARCHIVED -> ExamRunState.valueOf(state.name());
        };
    }
}
