package com.chalknboard.question.application;

import java.util.List;
import java.util.UUID;

/** Inbound port (ACL-facing) used by the session and result contexts. Never exposes answer keys to candidates. */
public interface QuestionQueryUseCase {

    /** The question at {@code index} in the candidate's order. Seed null means authored order. */
    QuestionForCandidate getForCandidate(UUID examId, int index, Long seed, boolean shuffleOptions);

    /** Active question ids in authored order. */
    List<UUID> getAllActiveIds(UUID examId);

    int countActive(UUID examId);

    /** Scoring inputs for every active question of the exam. */
    List<AnswerKeyView> answerKeys(UUID examId);
}
