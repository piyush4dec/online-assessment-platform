package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.candidate.domain.InviteToken;
import com.chalknboard.shared.domain.Email;

/** Translates between the pure {@link ExamCandidate} aggregate and its persistence entity. */
final class CandidateMapper {

    private CandidateMapper() {
    }

    static ExamCandidate toDomain(CandidateEntity entity) {
        InviteToken token = entity.getInviteToken() == null ? null : new InviteToken(entity.getInviteToken());
        return ExamCandidate.reconstitute(
                entity.getId(),
                entity.getInstitutionId(),
                entity.getExamId(),
                entity.getFirstName(),
                entity.getLastName(),
                new Email(entity.getEmail()),
                entity.getRollNumber(),
                entity.getSection(),
                entity.getStatus(),
                token,
                entity.getInviteSentAt(),
                entity.getCreatedAt());
    }

    static CandidateEntity toEntity(ExamCandidate candidate) {
        InviteToken token = candidate.getInviteToken();
        return new CandidateEntity(
                candidate.getId(),
                candidate.getInstitutionId(),
                candidate.getExamId(),
                candidate.getFirstName(),
                candidate.getLastName(),
                candidate.getEmail().value(),
                candidate.getRollNumber(),
                candidate.getSection(),
                candidate.getStatus(),
                token == null ? null : token.value(),
                candidate.getInviteSentAt(),
                candidate.getCreatedAt());
    }
}
