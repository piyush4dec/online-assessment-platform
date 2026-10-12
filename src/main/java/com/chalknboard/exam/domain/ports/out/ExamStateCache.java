package com.chalknboard.exam.domain.ports.out;

import java.util.Optional;
import com.chalknboard.exam.domain.model.ExamState;
import java.util.UUID;

/**
 * Outbound port: fast exam state for the hot path ({@code exam:state:{id}}) and the pause
 * timestamp ({@code exam:pause:{id}}). The database remains the source of truth.
 */
public interface ExamStateCache {

    void putState(UUID examId, ExamState state);

    Optional<ExamState> getState(UUID examId);

    void putPausedAt(UUID examId, long epochMs);

    Optional<Long> getPausedAt(UUID examId);

    void clearPausedAt(UUID examId);
}
