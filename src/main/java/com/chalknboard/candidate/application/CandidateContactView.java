package com.chalknboard.candidate.application;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Notification-facing view of a candidate. Deliberately not the aggregate: other contexts must not
 * depend on candidate's domain model, only on the fields they need to address an email.
 *
 * @param inviteToken the access token, or {@code null} when it has not been assigned yet
 */
public record CandidateContactView(
        UUID candidateId,
        String email,
        String fullName,
        @Nullable String inviteToken
) {
}
