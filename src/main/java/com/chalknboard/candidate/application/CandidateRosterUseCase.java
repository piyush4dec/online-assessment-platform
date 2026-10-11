package com.chalknboard.candidate.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Inbound port over the candidate roster, used by the result context to label report rows. Read-only
 * and tenant-free so it can run from the async report worker as well as an admin request.
 */
public interface CandidateRosterUseCase {

    List<CandidateRosterView> roster(UUID examId);

    Optional<CandidateRosterView> byId(UUID candidateId);
}
