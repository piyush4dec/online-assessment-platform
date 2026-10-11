package com.chalknboard.session.application;

import java.util.UUID;

/**
 * Inbound port used by the exam context through its {@code SessionLifecyclePort} ACL: pause pushes
 * every live deadline forward, force-close submits every active attempt.
 */
public interface AutoSubmitAllUseCase {

    void shiftTimers(UUID examId, long pauseElapsedMs);

    void autoSubmitAll(UUID examId);
}
