package com.chalknboard.session.domain;

import java.util.UUID;

/**
 * A candidate that has proved ownership of an invite token and email. This is the session context's
 * own representation — it is produced by the {@link CandidatePort} ACL adapter and deliberately does
 * not leak the candidate aggregate across the boundary.
 */
public record VerifiedCandidate(UUID candidateId, UUID institutionId, UUID examId) {

    public VerifiedCandidate {
        if (candidateId == null || institutionId == null || examId == null) {
            throw new IllegalArgumentException("candidateId, institutionId and examId are required");
        }
    }
}
