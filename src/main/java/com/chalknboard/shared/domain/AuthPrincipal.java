package com.chalknboard.shared.domain;

import java.security.Principal;
import java.util.UUID;

/**
 * Authenticated caller, built by the JWT filter. Admins have null examId/sessionId.
 * subjectId is the userId for admins and the candidateId for candidates.
 */
public record AuthPrincipal(
        UUID subjectId,
        UserRole role,
        UUID institutionId,
        String jti,
        UUID examId,
        UUID sessionId
) implements Principal {

    public AuthPrincipal {
        if (subjectId == null || role == null || institutionId == null) {
            throw new IllegalArgumentException("subjectId, role and institutionId are required");
        }
    }

    public boolean isAdmin() {
        return role == UserRole.INSTITUTION_ADMIN;
    }

    public boolean isCandidate() {
        return role == UserRole.CANDIDATE;
    }

    @Override
    public String getName() {
        return subjectId.toString();
    }
}
