package com.chalknboard.exam.infra.adapter.out.client;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.CandidateCountPort;
import java.util.UUID;

/** ACL adapter: exam publish validation counts registered candidates via the candidate context. */
public class CandidateCountAclAdapter implements CandidateCountPort {

    private final CandidateCountUseCase candidates;

    public CandidateCountAclAdapter(CandidateCountUseCase candidates) {
        this.candidates = candidates;
    }

    @Override
    public int countRegistered(UUID examId) {
        return candidates.countRegistered(examId);
    }
}
