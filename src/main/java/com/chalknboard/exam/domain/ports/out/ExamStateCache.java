package com.chalknboard.exam.domain.ports.out;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort.Status;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound port: fast exam state for the hot path ({@code exam:state:{id}}) and the pause
 * timestamp ({@code exam:pause:{id}}). The database remains the source of truth.
 */
public interface ExamStateCache {

    void putState(UUID examId, Status state);

    Optional<Status> getState(UUID examId);

    void putPausedAt(UUID examId, long epochMs);

    Optional<Long> getPausedAt(UUID examId);

    void clearPausedAt(UUID examId);
}
