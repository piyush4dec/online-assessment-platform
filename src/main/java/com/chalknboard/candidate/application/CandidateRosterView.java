package com.chalknboard.candidate.application;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Roster-facing view of a candidate, used by the result context's report/rank list. Deliberately
 * not the aggregate, so other contexts depend only on the fields they render.
 */
public record CandidateRosterView(UUID candidateId, String fullName, @Nullable String rollNumber, String email) {
}
