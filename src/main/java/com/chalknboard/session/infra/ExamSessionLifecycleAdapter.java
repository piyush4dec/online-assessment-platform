package com.chalknboard.session.infra;

import com.chalknboard.exam.domain.ports.out.ExamDependencies.SessionLifecyclePort;
import com.chalknboard.session.application.AutoSubmitAllUseCase;
import java.util.UUID;

/**
 * ACL adapter owned by the session context: serves the exam context's pause/resume/force-close
 * by driving session timers through this context's inbound port. Lives here (not in exam) so
 * the module dependency points one way — session already reads exam state; exam must not also
 * reach into session.
 */
class ExamSessionLifecycleAdapter implements SessionLifecyclePort {

    private final AutoSubmitAllUseCase sessions;

    ExamSessionLifecycleAdapter(AutoSubmitAllUseCase sessions) {
        this.sessions = sessions;
    }

    @Override
    public void shiftTimers(UUID examId, long pauseElapsedMs) {
        sessions.shiftTimers(examId, pauseElapsedMs);
    }

    @Override
    public void autoSubmitAll(UUID examId) {
        sessions.autoSubmitAll(examId);
    }
}
