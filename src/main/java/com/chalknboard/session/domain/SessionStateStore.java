package com.chalknboard.session.domain;

import java.util.Optional;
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
}
