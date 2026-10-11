package com.chalknboard.session.infra;

import com.chalknboard.session.domain.ExamSession;
import com.chalknboard.session.domain.SessionTimer;

/** Maps the {@link ExamSession} aggregate to and from its JPA entity. */
final class SessionMapper {

    private SessionMapper() {
    }

    static SessionEntity toEntity(ExamSession session) {
        return new SessionEntity(
                session.getId(),
                session.getInstitutionId(),
                session.getExamId(),
                session.getCandidateId(),
                session.getStatus(),
                session.getQuestionSeed(),
                session.getCurrentQuestionIdx(),
                session.getTimer().umbrellaRemainingMs(),
                session.getTimer().startedAtMs(),
                session.getStartedAt(),
                session.getCompletedAt(),
                session.getDisconnectedAt(),
                session.getRecoveryAttemptsUsed(),
                session.getSubmitReason(),
                session.getIpAddress(),
                session.getUserAgent(),
                session.getCreatedAt(),
                session.getUpdatedAt());
    }

    static ExamSession toDomain(SessionEntity entity) {
        return ExamSession.reconstitute(
                entity.getId(),
                entity.getInstitutionId(),
                entity.getExamId(),
                entity.getCandidateId(),
                entity.getStatus(),
                entity.getQuestionSeed(),
                entity.getCurrentQuestionIdx(),
                new SessionTimer(entity.getUmbrellaRemainingMs(), entity.getStartedAtMs()),
                entity.getRecoveryAttemptsUsed(),
                entity.getSubmitReason(),
                entity.getStartedAt(),
                entity.getCompletedAt(),
                entity.getDisconnectedAt(),
                entity.getIpAddress(),
                entity.getUserAgent(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
