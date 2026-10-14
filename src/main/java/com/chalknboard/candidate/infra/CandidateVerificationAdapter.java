package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.application.VerifyCandidateUseCase;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.candidate.domain.ports.CandidateVerificationPort;
import com.chalknboard.candidate.domain.ports.CandidateVerificationPort.VerifiedCandidate;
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
    public VerifiedCandidate verifyAndGet(String inviteToken, String inputEmail, UUID examId) {
        ExamCandidate candidate = verify.verifyAndGet(inviteToken, inputEmail, examId);
        return new VerifiedCandidate(candidate.getId(), candidate.getInstitutionId(), candidate.getExamId());
    }
}
