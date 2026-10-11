package com.chalknboard.session.infra;

import com.chalknboard.session.domain.CandidateAnswer;

/** Maps a {@link CandidateAnswer} to and from its JPA entity. */
final class AnswerMapper {

    private AnswerMapper() {
    }

    static AnswerEntity toEntity(CandidateAnswer answer) {
        return new AnswerEntity(
                answer.getId(),
                answer.getSessionId(),
                answer.getQuestionId(),
                answer.getSelectedOptions(),
                answer.isUnanswered(),
                answer.getSubmittedAt(),
                answer.getTimeTakenMs());
    }

    static CandidateAnswer toDomain(AnswerEntity entity) {
        return CandidateAnswer.reconstitute(
                entity.getId(),
                entity.getSessionId(),
                entity.getQuestionId(),
                entity.getSelectedOptions(),
                entity.isUnanswered(),
                entity.getSubmittedAt(),
                entity.getTimeTakenMs());
    }
}
