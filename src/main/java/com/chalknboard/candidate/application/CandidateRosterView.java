package com.chalknboard.candidate.application;

import java.util.UUID;

/**
 * Roster-facing view of a candidate, used by the result context's report/rank list. Deliberately
 * not the aggregate, so other contexts depend only on the fields they render.
 */
public record CandidateRosterView(UUID candidateId, String fullName, String rollNumber, String email) {
}
