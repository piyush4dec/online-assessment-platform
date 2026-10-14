package com.chalknboard.candidate.application;

import com.chalknboard.candidate.domain.ExamCandidate;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Admin view of an exam candidate. */
public record CandidateResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        @Nullable String rollNumber,
        @Nullable String section,
        String status,
        @Nullable Instant inviteSentAt,
        @Nullable String inviteToken
) {

    public static CandidateResponse from(ExamCandidate candidate) {
        return new CandidateResponse(
                candidate.getId(),
                candidate.getFirstName(),
                candidate.getLastName(),
                candidate.getEmail().value(),
                candidate.getRollNumber(),
                candidate.getSection(),
                candidate.getStatus().name(),
                candidate.getInviteSentAt(),
                candidate.getInviteToken() == null ? null : candidate.getInviteToken().value());
    }
}
