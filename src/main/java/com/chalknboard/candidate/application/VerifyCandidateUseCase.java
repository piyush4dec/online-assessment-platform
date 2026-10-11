package com.chalknboard.candidate.application;

import com.chalknboard.candidate.domain.ExamCandidate;
import java.util.UUID;

/** Inbound port behind the {@link com.chalknboard.candidate.domain.CandidateVerificationPort} ACL. */
public interface VerifyCandidateUseCase {

    ExamCandidate verifyAndGet(String inviteToken, String inputEmail, UUID examId);
}
