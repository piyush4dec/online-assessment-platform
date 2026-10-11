package com.chalknboard.candidate.application;

import java.util.UUID;

/** Inbound port behind the exam context's {@code CandidateCountPort} ACL. */
public interface CandidateCountUseCase {

    /** Candidates still on the roster (removed candidates excluded). */
    int countRegistered(UUID examId);
}
