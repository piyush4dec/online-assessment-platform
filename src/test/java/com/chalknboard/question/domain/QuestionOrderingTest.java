package com.chalknboard.question.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.shared.domain.QuestionType;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuestionOrderingTest {

    private static Question questionAt(int order) {
        List<OptionSpec> options = List.of(
                new OptionSpec("A", "a", true), new OptionSpec("B", "b", false),
                new OptionSpec("C", "c", false), new OptionSpec("D", "d", false));
        return Question.create(UUID.randomUUID(), UUID.randomUUID(), "Q" + order, QuestionType.MCQ_SINGLE,
                options, null, null, order);
    }

    @Test
    void authoredOrderFollowsDisplayOrderRegardlessOfInputOrder() {
        Question q1 = questionAt(1);
        Question q2 = questionAt(2);
        Question q3 = questionAt(3);

        List<Question> ordered = QuestionOrdering.order(List.of(q3, q1, q2), null);

        assertThat(ordered).containsExactly(q1, q2, q3);
    }

    @Test
    void sameSeedAlwaysProducesSameQuestionOrder() {
        List<Question> questions = List.of(questionAt(1), questionAt(2), questionAt(3), questionAt(4), questionAt(5));

        List<Question> first = QuestionOrdering.order(questions, 42L);
        List<Question> second = QuestionOrdering.order(questions, 42L);

        assertThat(first).containsExactlyElementsOf(second);
    }

    @Test
    void differentSeedsUsuallyProduceDifferentOrders() {
        List<Question> questions = List.of(questionAt(1), questionAt(2), questionAt(3), questionAt(4), questionAt(5),
                questionAt(6), questionAt(7), questionAt(8));

        assertThat(QuestionOrdering.order(questions, 1L)).isNotEqualTo(QuestionOrdering.order(questions, 2L));
    }

    @Test
    void shuffleKeepsEveryQuestionExactlyOnce() {
        List<Question> questions = List.of(questionAt(1), questionAt(2), questionAt(3));

        assertThat(QuestionOrdering.order(questions, 99L)).containsExactlyInAnyOrderElementsOf(questions);
    }

    @Test
    void optionOrderIsDeterministicForASeedButNotAuthored() {
        Question question = questionAt(1);

        List<QuestionOption> a = QuestionOrdering.options(question, 7L);
        List<QuestionOption> b = QuestionOrdering.options(question, 7L);

        assertThat(a).containsExactlyElementsOf(b);
        assertThat(a).containsExactlyInAnyOrderElementsOf(question.getOptions());
    }

    @Test
    void optionsStayInAuthoredOrderWithoutSeed() {
        Question question = questionAt(1);

        assertThat(QuestionOrdering.options(question, null))
                .extracting(QuestionOption::getOptionLabel).containsExactly("A", "B", "C", "D");
    }
}
