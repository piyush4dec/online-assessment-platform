package com.chalknboard.session.application;

import com.chalknboard.shared.domain.AuthPrincipal;
import java.util.UUID;

/**
 * Inbound port: allows a candidate to jump to any question by index.
 * Only permitted when the exam is configured with {@code timerMode = EXAM} (free navigation).
 */
public interface NavigateQuestionUseCase {

    /** Returns the question at {@code targetIndex} for the caller's active session. */
    NavigateQuestionResponse navigate(UUID sessionId, int targetIndex, AuthPrincipal principal);
}
