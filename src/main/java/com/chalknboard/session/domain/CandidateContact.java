package com.chalknboard.session.domain;

import java.util.UUID;

/**
 * Contact details the session context needs when it asks another context to email a candidate
 * (e.g. a recovery link). A session-local ACL view, so the candidate aggregate never crosses the
 * boundary.
 */
public record CandidateContact(UUID candidateId, String email, String fullName) {
}
