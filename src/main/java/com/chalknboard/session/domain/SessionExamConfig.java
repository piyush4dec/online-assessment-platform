package com.chalknboard.session.domain;

import com.chalknboard.shared.domain.TimerMode;

/**
 * The subset of exam settings the session context needs. Kept local so the session domain never
 * depends on the exam aggregate; the ACL adapter maps the real config onto this record.
 */
public record SessionExamConfig(
        int umbrellaDurationSecs,
        int defaultQuestionSecs,
        boolean randomizeQuestions,
        boolean randomizeOptions,
        int maxRecoveryAttempts,
        int graceWindowSecs,
        int disconnectTimeoutSecs,
        TimerMode timerMode
) {
    /** Convenience: true when the exam uses a single total-exam countdown with free navigation. */
    public boolean isExamTimed() {
        return timerMode == TimerMode.EXAM;
    }
}
