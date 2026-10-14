package com.chalknboard.question.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import org.jspecify.annotations.Nullable;

/**
 * Deterministic presentation order. The same seed always yields the same order, so a candidate who
 * reconnects sees the questions and options exactly as before.
 */
public final class QuestionOrdering {

    private QuestionOrdering() {
    }

    /** Authored order, or a seeded shuffle when the exam randomises questions. */
    public static List<Question> order(List<Question> questions, @Nullable Long seed) {
        List<Question> authored = new ArrayList<>(questions);
        authored.sort(Comparator.comparing(q -> q.getDisplayOrder() == null ? Integer.MAX_VALUE : q.getDisplayOrder()));
        if (seed != null) {
            Collections.shuffle(authored, new Random(seed));
        }
        return authored;
    }

    /** Seeded option order; the question id is mixed in so each question shuffles independently. */
    public static List<QuestionOption> options(Question question, @Nullable Long seed) {
        List<QuestionOption> copy = new ArrayList<>(question.getOptions());
        if (seed != null) {
            Collections.shuffle(copy, new Random(seed ^ question.getId().getMostSignificantBits()));
        }
        return copy;
    }
}
