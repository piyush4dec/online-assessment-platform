package com.chalknboard.exam.infra;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.exam.domain.ExamDependencies.CandidateCountPort;
import java.util.UUID;

/** ACL adapter: exam publish validation counts registered candidates via the candidate context. */
class CandidateCountAclAdapter implements CandidateCountPort {

    private final CandidateCountUseCase candidates;

    CandidateCountAclAdapter(CandidateCountUseCase candidates) {
        this.candidates = candidates;
    }

    @Override
    public int countRegistered(UUID examId) {
        return candidates.countRegistered(examId);
    }
}
