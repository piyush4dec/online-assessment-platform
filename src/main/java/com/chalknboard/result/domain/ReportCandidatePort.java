package com.chalknboard.result.domain;

import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** ACL port over the candidate context: display identity for report rows. */
public interface ReportCandidatePort {

    Map<UUID, CandidateIdentity> identities(UUID examId);

    record CandidateIdentity(UUID candidateId, String fullName, @Nullable String rollNumber) {
    }
}
