package com.chalknboard.exam.domain.model;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.TimerMode;
import java.math.BigDecimal;

/** Immutable exam settings. Validated on construction, so an invalid config cannot exist. */
public record ExamConfig(
        int umbrellaDurationSecs,
        int defaultQuestionSecs,
        BigDecimal marksPerCorrect,
        boolean showScoreToCandidate,
        boolean showCorrectAnswers,
        boolean randomizeQuestions,
        boolean randomizeOptions,
        boolean allowRecovery,
        int maxRecoveryAttempts,
        int graceWindowSecs,
        int disconnectTimeoutSecs,
        boolean sendReminder,
        boolean showAnswerFeedback,
        TimerMode timerMode
) {

    static final int MIN_UMBRELLA_SECS = 300;
    static final int MIN_GRACE_SECS = 60;
    static final int MAX_RECOVERY_ATTEMPTS = 3;

    public ExamConfig {
        if (timerMode == null) timerMode = TimerMode.QUESTION;
        if (umbrellaDurationSecs < MIN_UMBRELLA_SECS) {
            throw new BusinessRuleException("UMBRELLA_TOO_SHORT");
        }
        if (maxRecoveryAttempts < 1 || maxRecoveryAttempts > MAX_RECOVERY_ATTEMPTS) {
            throw new BusinessRuleException("INVALID_RECOVERY_ATTEMPTS");
        }
        if (graceWindowSecs < MIN_GRACE_SECS) {
            throw new BusinessRuleException("GRACE_WINDOW_TOO_SHORT");
        }
        // Per-question timer is only relevant in QUESTION mode
        if (timerMode == TimerMode.QUESTION && defaultQuestionSecs <= 0) {
            throw new BusinessRuleException("INVALID_QUESTION_TIMER");
        }
        if (marksPerCorrect == null || marksPerCorrect.signum() <= 0) {
            throw new BusinessRuleException("INVALID_MARKS");
        }
    }
}
