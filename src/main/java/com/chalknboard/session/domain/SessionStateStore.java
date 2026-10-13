package com.chalknboard.session.domain;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Outbound port for the Redis hot state. This is a cache: it may be missing (expired grace window)
 * and the database remains authoritative.
 */
public interface SessionStateStore {

    void save(UUID candidateId, UUID examId, SessionRedisState state, long ttlSecs);

    Optional<SessionRedisState> find(UUID candidateId, UUID examId);

    void updateIndex(UUID candidateId, UUID examId, int index);

    void updateTimer(UUID candidateId, UUID examId, long remainingMs);

    void shiftStartedAt(UUID candidateId, UUID examId, long elapsedMs);

    void setTtl(UUID candidateId, UUID examId, long seconds);

    void delete(UUID candidateId, UUID examId);

    boolean exists(UUID candidateId, UUID examId);

    /** Marks a question as answered or skipped for the question navigator grid (FEAT-001). */
    void addAnswered(UUID candidateId, UUID examId, UUID questionId);

    void addSkipped(UUID candidateId, UUID examId, UUID questionId);

    /** Question ids in this state for the navigator; empty on a miss (callers reseed from PG). */
    Set<UUID> answeredIds(UUID candidateId, UUID examId);

    Set<UUID> skippedIds(UUID candidateId, UUID examId);

    /** Caches the exam's authored-order question ids so transitions avoid re-reading every question. */
    void saveQuestionIds(UUID examId, List<UUID> ids, long ttlSecs);

    /** Cached authored-order question ids, or an empty list on a miss. */
    List<UUID> findQuestionIds(UUID examId);

    void deleteQuestionIds(UUID examId);
}
