package com.chalknboard.session.domain;

import java.util.Optional;
import java.util.UUID;

/** ACL port: verifies a candidate's invite token + email for an exam, and resolves a candidate's contact details. */
public interface CandidatePort {

    VerifiedCandidate verifyAndGet(String inviteToken, String email, UUID examId);

    Optional<CandidateContact> contactOf(UUID candidateId);
}
