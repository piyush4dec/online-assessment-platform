package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.ExamDependencies.SessionLifecyclePort;
import com.chalknboard.session.application.AutoSubmitAllUseCase;
import java.util.UUID;

/** ACL adapter: exam pause/resume/force-close drive session timers and auto-submission. */
class SessionLifecycleAclAdapter implements SessionLifecyclePort {

    private final AutoSubmitAllUseCase sessions;

    SessionLifecycleAclAdapter(AutoSubmitAllUseCase sessions) {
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
