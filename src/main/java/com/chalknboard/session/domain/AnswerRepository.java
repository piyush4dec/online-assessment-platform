package com.chalknboard.session.domain;

import java.util.List;
import java.util.UUID;

/** Outbound port for answers. Insert-only: answers are never updated. */
public interface AnswerRepository {

    void saveAll(List<CandidateAnswer> answers);

    List<UUID> findAnsweredQuestionIds(UUID sessionId);

    List<CandidateAnswer> findBySessionId(UUID sessionId);
}
