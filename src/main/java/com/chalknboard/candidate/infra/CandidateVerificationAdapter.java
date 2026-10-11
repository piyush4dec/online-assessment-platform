package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.application.VerifyCandidateUseCase;
import com.chalknboard.candidate.domain.CandidateVerificationPort;
import com.chalknboard.candidate.domain.ExamCandidate;
import java.util.UUID;

/**
 * ACL adapter: the session domain verifies a candidate through this port, which delegates to the
 * candidate context's inbound use case. No candidate repository is exposed across the boundary.
 */
class CandidateVerificationAdapter implements CandidateVerificationPort {

    private final VerifyCandidateUseCase verify;

    CandidateVerificationAdapter(VerifyCandidateUseCase verify) {
        this.verify = verify;
    }

    @Override
    public ExamCandidate verifyAndGet(String inviteToken, String inputEmail, UUID examId) {
        return verify.verifyAndGet(inviteToken, inputEmail, examId);
    }
}
