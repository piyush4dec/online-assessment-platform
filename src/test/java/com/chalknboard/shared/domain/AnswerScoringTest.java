package com.chalknboard.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AnswerScoringTest {

    private static final BigDecimal ONE = BigDecimal.ONE;

    @Test
    void singleChoiceAwardsFullMarksOnlyForExactCorrectLabel() {
        Set<String> correct = Set.of("B");

        assertThat(AnswerScoring.score(QuestionType.MCQ_SINGLE, correct, List.of("B"), ONE)).isEqualByComparingTo("1");
        assertThat(AnswerScoring.score(QuestionType.MCQ_SINGLE, correct, List.of("A"), ONE)).isEqualByComparingTo("0");
    }

    @Test
    void singleChoiceRejectsMultipleSelections() {
        assertThat(AnswerScoring.score(QuestionType.MCQ_SINGLE, Set.of("B"), List.of("A", "B"), ONE))
                .isEqualByComparingTo("0");
    }

    @Test
    void trueFalseBehavesLikeSingleChoice() {
        assertThat(AnswerScoring.score(QuestionType.TRUE_FALSE, Set.of("A"), List.of("A"), ONE))
                .isEqualByComparingTo("1");
        assertThat(AnswerScoring.score(QuestionType.TRUE_FALSE, Set.of("A"), List.of("B"), ONE))
                .isEqualByComparingTo("0");
    }

    @Test
    void multiChoiceAwardsOnePerCorrectSelectionWithNoPenaltyForWrongPicks() {
        Set<String> correct = Set.of("A", "C", "E");

        assertThat(AnswerScoring.score(QuestionType.MCQ_MULTI, correct, List.of("A", "C"), ONE))
                .isEqualByComparingTo("2");
        assertThat(AnswerScoring.score(QuestionType.MCQ_MULTI, correct, List.of("A", "B", "D"), ONE))
                .isEqualByComparingTo("1");
        assertThat(AnswerScoring.score(QuestionType.MCQ_MULTI, correct, List.of("A", "C", "E", "B"), ONE))
                .isEqualByComparingTo("3");
    }

    @Test
    void emptyOrNullSelectionScoresZero() {
        assertThat(AnswerScoring.score(QuestionType.MCQ_MULTI, Set.of("A", "B"), List.of(), ONE))
                .isEqualByComparingTo("0");
        assertThat(AnswerScoring.score(QuestionType.MCQ_SINGLE, Set.of("A"), null, ONE))
                .isEqualByComparingTo("0");
    }

    @Test
    void nullLabelsInsideSelectionAreIgnored() {
        List<String> withNull = Arrays.asList("A", null);

        assertThat(AnswerScoring.score(QuestionType.MCQ_SINGLE, Set.of("A"), withNull, ONE))
                .isEqualByComparingTo("1");
        assertThat(AnswerScoring.score(QuestionType.MCQ_MULTI, Set.of("A", "B"), withNull, ONE))
                .isEqualByComparingTo("1");
    }

    @Test
    void marksScaleTheAward() {
        BigDecimal marks = new BigDecimal("2.50");

        assertThat(AnswerScoring.score(QuestionType.MCQ_MULTI, Set.of("A", "B"), List.of("A", "B"), marks))
                .isEqualByComparingTo("5.00");
    }

    @Test
    void maxScoreForSingleChoiceIsOneUnit() {
        assertThat(AnswerScoring.maxScore(QuestionType.MCQ_SINGLE, 1, new BigDecimal("3"))).isEqualByComparingTo("3");
        assertThat(AnswerScoring.maxScore(QuestionType.TRUE_FALSE, 1, new BigDecimal("3"))).isEqualByComparingTo("3");
    }

    @Test
    void maxScoreForMultiChoiceIsUnitsTimesCorrectCount() {
        assertThat(AnswerScoring.maxScore(QuestionType.MCQ_MULTI, 3, new BigDecimal("2"))).isEqualByComparingTo("6");
    }
}
