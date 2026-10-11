package com.chalknboard.result.application;

import java.util.UUID;

/** Reads a candidate's own result for a finished session. */
public interface GetCandidateResultUseCase {

    CandidateResultResponse getForSession(UUID sessionId, UUID requesterCandidateId);
}
