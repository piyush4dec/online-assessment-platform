package com.chalknboard.session.application;

import java.util.List;
import java.util.UUID;

/**
 * Inbound port that feeds the result context. Runs on the async results worker, so nothing here
 * requires a tenant context.
 */
public interface SessionResultSourceUseCase {

    /** Sessions that reached {@code COMPLETED}, which are the only ones that get scored. */
    List<SessionResultView> completedSessions(UUID examId);

    /** All stored answers for one session (answered and explicitly-unanswered rows). */
    List<AnswerView> answers(UUID sessionId);

    /** Number of sessions that were ever started for the exam. */
    int startedSessionCount(UUID examId);
}
