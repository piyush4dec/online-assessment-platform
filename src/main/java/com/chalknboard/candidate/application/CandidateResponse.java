package com.chalknboard.candidate.application;

import com.chalknboard.candidate.domain.ExamCandidate;
import java.time.Instant;
import java.util.UUID;

/** Admin view of an exam candidate. */
public record CandidateResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String rollNumber,
        String section,
        String status,
        Instant inviteSentAt,
        String inviteToken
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
