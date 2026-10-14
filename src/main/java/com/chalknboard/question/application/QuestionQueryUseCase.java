package com.chalknboard.question.application;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Inbound port (ACL-facing) used by the session and result contexts. Never exposes answer keys to candidates. */
public interface QuestionQueryUseCase {

    /** The question at {@code index} in the candidate's order. Seed null means authored order. */
    QuestionForCandidate getForCandidate(UUID examId, int index, @Nullable Long seed, boolean shuffleOptions);

    /**
     * The question with the given id, presented as if it were at {@code index} of {@code total}. Used
     * by the runner when the ordered id list comes from the Redis question cache instead of re-reading
     * every question (OPT-001).
     */
    QuestionForCandidate getById(UUID examId, UUID questionId, int index, int total, @Nullable Long seed,
            boolean shuffleOptions);

    /**
     * Reorders an authored-order id list into the candidate's presentation order for {@code seed}.
     * Mirrors {@code QuestionOrdering.order} so the cached id list yields the same order as a full read.
     */
    List<UUID> shuffleIds(List<UUID> authoredOrderIds, @Nullable Long seed);

    /** Active question ids in authored (display) order. */
    List<UUID> getAllActiveIds(UUID examId);

    int countActive(UUID examId);

    /** Scoring inputs for every active question of the exam. */
    List<AnswerKeyView> answerKeys(UUID examId);
}
