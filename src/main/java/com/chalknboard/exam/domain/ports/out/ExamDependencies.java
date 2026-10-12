package com.chalknboard.exam.domain.ports.out;

import java.util.UUID;

/**
 * Outbound ports the exam context needs from other contexts (ACL, DP-E). Each is implemented in
 * exam/infra by an adapter that calls the other context's inbound use-case port.
 */
public final class ExamDependencies {

    private ExamDependencies() {
    }

    /** Number of active questions in the exam. Used to validate publishing. */
    public interface QuestionCountPort {
        int countActive(UUID examId);
    }

    /** Number of registered (not removed) candidates. Used to validate publishing. */
    public interface CandidateCountPort {
        int countRegistered(UUID examId);
    }

    /** Session-side effects of exam lifecycle changes. */
    public interface SessionLifecyclePort {

        /** Pushes every active session's deadline forward by the pause duration. */
        void shiftTimers(UUID examId, long pauseElapsedMs);

        /** Submits every in-progress session, marking unanswered questions. */
        void autoSubmitAll(UUID examId);
    }
}
