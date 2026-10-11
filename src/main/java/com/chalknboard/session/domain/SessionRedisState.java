package com.chalknboard.session.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Hot-path mirror of a session held in Redis. It is never the source of truth — the database is —
 * but it lets answer submission avoid reading the whole aggregate on every call.
 */
public record SessionRedisState(
        UUID sessionId,
        UUID candidateId,
        UUID examId,
        SessionStatus status,
        int currentQuestionIdx,
        long remainingMs,
        long startedAtMs
) {

    public SessionRedisState {
        Objects.requireNonNull(sessionId);
        Objects.requireNonNull(candidateId);
        Objects.requireNonNull(examId);
        Objects.requireNonNull(status);
    }

    public static SessionRedisState from(ExamSession session) {
        return new SessionRedisState(
                session.getId(),
                session.getCandidateId(),
                session.getExamId(),
                session.getStatus(),
                session.getCurrentQuestionIdx(),
                session.getTimer().computeRemaining(session.getTimer().startedAtMs()),
                session.getTimer().startedAtMs());
    }

    public SessionRedisState withIndex(int index) {
        return new SessionRedisState(sessionId, candidateId, examId, status, index, remainingMs, startedAtMs);
    }

    public SessionRedisState withRemaining(long newRemainingMs) {
        return new SessionRedisState(sessionId, candidateId, examId, status, currentQuestionIdx,
                newRemainingMs, startedAtMs);
    }

    public SessionRedisState shiftStartedAt(long elapsedMs) {
        return new SessionRedisState(sessionId, candidateId, examId, status, currentQuestionIdx,
                remainingMs, startedAtMs + elapsedMs);
    }
}
