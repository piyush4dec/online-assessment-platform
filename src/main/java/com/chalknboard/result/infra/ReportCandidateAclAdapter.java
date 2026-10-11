package com.chalknboard.result.infra;

import com.chalknboard.candidate.application.CandidateRosterUseCase;
import com.chalknboard.result.domain.ReportCandidatePort;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** ACL adapter over the candidate roster, mapping roster views to result-local identities. */
class ReportCandidateAclAdapter implements ReportCandidatePort {

    private final CandidateRosterUseCase candidates;

    ReportCandidateAclAdapter(CandidateRosterUseCase candidates) {
        this.candidates = candidates;
    }

    @Override
    public Map<UUID, CandidateIdentity> identities(UUID examId) {
        return candidates.roster(examId).stream().collect(Collectors.toMap(
                view -> view.candidateId(),
                view -> new CandidateIdentity(view.candidateId(), view.fullName(), view.rollNumber()),
                (first, second) -> first,
                LinkedHashMap::new));
    }
}
