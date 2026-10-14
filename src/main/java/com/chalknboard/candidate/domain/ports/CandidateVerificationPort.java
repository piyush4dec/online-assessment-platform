package com.chalknboard.candidate.domain.ports;

import java.util.UUID;

/**
 * ACL port used by the session domain to turn an invite token + typed email into a verified
 * candidate. Backed by an adapter over this context's inbound use case.
 */
public interface CandidateVerificationPort {

    /** Minimal verified identity; never the aggregate. */
    record VerifiedCandidate(UUID candidateId, UUID institutionId, UUID examId) {
    }

    VerifiedCandidate verifyAndGet(String inviteToken, String inputEmail, UUID examId);
}
