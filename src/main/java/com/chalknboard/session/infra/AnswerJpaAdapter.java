package com.chalknboard.session.infra;

import com.chalknboard.session.domain.AnswerRepository;
import com.chalknboard.session.domain.CandidateAnswer;
import java.util.List;
import java.util.UUID;

/** JPA implementation of the insert-only answer repository port. */
class AnswerJpaAdapter implements AnswerRepository {

    private final AnswerJpaRepository jpa;

    AnswerJpaAdapter(AnswerJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void saveAll(List<CandidateAnswer> answers) {
        if (answers.isEmpty()) {
            return;
        }
        jpa.saveAll(answers.stream().map(AnswerMapper::toEntity).toList());
    }

    @Override
    public List<UUID> findAnsweredQuestionIds(UUID sessionId) {
        return jpa.findQuestionIdsBySessionId(sessionId);
    }

    @Override
    public List<CandidateAnswer> findBySessionId(UUID sessionId) {
        return jpa.findBySessionId(sessionId).stream().map(AnswerMapper::toDomain).toList();
    }
}
