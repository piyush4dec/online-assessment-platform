package com.chalknboard.question.infra;

import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionRepository;
import com.chalknboard.question.domain.QuestionStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the question repository port. Operates on entities, returns domain. */
class QuestionJpaAdapter implements QuestionRepository {

    private final QuestionJpaRepository jpa;

    QuestionJpaAdapter(QuestionJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Question save(Question question) {
        QuestionEntity saved = jpa.save(QuestionMapper.toEntity(question));
        return QuestionMapper.toDomain(saved);
    }

    @Override
    public Optional<Question> findById(UUID id) {
        return jpa.findById(id).map(QuestionMapper::toDomain);
    }

    @Override
    public List<Question> findActiveByExamId(UUID examId) {
        return jpa.findByExamIdAndStatusOrderByDisplayOrderAsc(examId, QuestionStatus.ACTIVE).stream()
                .map(QuestionMapper::toDomain)
                .toList();
    }
}
