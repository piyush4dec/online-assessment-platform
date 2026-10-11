package com.chalknboard.question.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Outbound port for question persistence. */
public interface QuestionRepository {

    Question save(Question question);

    Optional<Question> findById(UUID id);

    /** Active questions of an exam, in authored (display) order. */
    List<Question> findActiveByExamId(UUID examId);
}
