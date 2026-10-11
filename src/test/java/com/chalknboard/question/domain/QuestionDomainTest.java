package com.chalknboard.question.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class QuestionDomainTest {

    static final UUID TENANT = UUID.randomUUID();
    static final UUID EXAM = UUID.randomUUID();
    static final BigDecimal EXAM_MARKS = BigDecimal.ONE;

    static OptionSpec opt(String label, boolean correct) {
        return new OptionSpec(label, "text " + label, correct);
    }

    static List<OptionSpec> singleOptions() {
        return List.of(opt("A", false), opt("B", true), opt("C", false), opt("D", false));
    }

    static Question singleChoice() {
        return Question.create(TENANT, EXAM, "What is 2+2?", QuestionType.MCQ_SINGLE,
                singleOptions(), 60, null, 1);
    }

    static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
    }

    @Nested
    class OptionSpecTests {

        @Test
        void normalisesLabelAndTrimsText() {
            OptionSpec spec = new OptionSpec("  a ", "  Four  ", true);

            assertThat(spec.label()).isEqualTo("A");
            assertThat(spec.text()).isEqualTo("Four");
        }

        @Test
        void requiresLabelAndText() {
            assertCode(() -> new OptionSpec(" ", "x", true), "OPTION_LABEL_REQUIRED");
            assertCode(() -> new OptionSpec("A", "  ", true), "OPTION_TEXT_REQUIRED");
        }
    }

    @Nested
    class CreationTests {

        @Test
        void createsActiveQuestionWithOrderedOptions() {
            Question q = singleChoice();

            assertThat(q.isActive()).isTrue();
            assertThat(q.getExamId()).isEqualTo(EXAM);
            assertThat(q.getInstitutionId()).isEqualTo(TENANT);
            assertThat(q.getOptions()).extracting(QuestionOption::getOptionLabel).containsExactly("A", "B", "C", "D");
            assertThat(q.getOptions()).extracting(QuestionOption::getDisplayOrder).containsExactly(0, 1, 2, 3);
            assertThat(q.getDisplayOrder()).isEqualTo(1);
            assertThat(q.getTimeLimitSecs()).isEqualTo(60);
        }

        @Test
        void sanitisesQuestionHtml() {
            Question q = Question.create(TENANT, EXAM, "<p>Safe</p><script>x()</script>", QuestionType.MCQ_SINGLE,
                    singleOptions(), null, null, 1);

            assertThat(q.getQuestionText()).contains("<p>Safe</p>").doesNotContain("script");
        }

        @Test
        void blankTextIsRejected() {
            assertCode(() -> Question.create(TENANT, EXAM, " ", QuestionType.MCQ_SINGLE,
                    singleOptions(), null, null, 1), "QUESTION_TEXT_REQUIRED");
        }

        @Test
        void optionCountMustBeBetweenTwoAndSix() {
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.MCQ_SINGLE,
                    List.of(opt("A", true)), null, null, 1), "OPTION_COUNT_INVALID");
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.MCQ_MULTI,
                    List.of(opt("A", true), opt("B", true), opt("C", false), opt("D", false),
                            opt("E", false), opt("F", false), opt("G", false)), null, null, 1), "OPTION_COUNT_INVALID");
        }

        @Test
        void duplicateLabelsAreRejected() {
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.MCQ_SINGLE,
                    List.of(opt("A", true), opt("a", false)), null, null, 1), "DUPLICATE_OPTION_LABEL");
        }

        @Test
        void singleChoiceNeedsExactlyOneCorrect() {
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.MCQ_SINGLE,
                    List.of(opt("A", true), opt("B", true)), null, null, 1), "MCQ_SINGLE_NEEDS_ONE_CORRECT");
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.MCQ_SINGLE,
                    List.of(opt("A", false), opt("B", false)), null, null, 1), "MCQ_SINGLE_NEEDS_ONE_CORRECT");
        }

        @Test
        void trueFalseMustHaveExactlyTwoOptionsAndOneCorrect() {
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.TRUE_FALSE,
                    List.of(opt("A", true), opt("B", false), opt("C", false)), null, null, 1), "TRUE_FALSE_INVALID");
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.TRUE_FALSE,
                    List.of(opt("A", true), opt("B", true)), null, null, 1), "TRUE_FALSE_INVALID");
        }

        @Test
        void multiChoiceNeedsAtLeastTwoCorrect() {
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.MCQ_MULTI,
                    List.of(opt("A", true), opt("B", false)), null, null, 1), "MCQ_MULTI_NEEDS_TWO_CORRECT");
        }

        @Test
        void nonPositiveMarksOverrideIsRejected() {
            assertCode(() -> Question.create(TENANT, EXAM, "q", QuestionType.MCQ_SINGLE,
                    singleOptions(), null, BigDecimal.ZERO, 1), "INVALID_MARKS");
        }
    }

    @Nested
    class ScoringTests {

        @Test
        void singleChoiceScoresExamMarksWhenCorrect() {
            Question q = singleChoice();

            assertThat(q.scoreAnswer(List.of("B"), EXAM_MARKS)).isEqualByComparingTo("1");
            assertThat(q.scoreAnswer(List.of("A"), EXAM_MARKS)).isEqualByComparingTo("0");
            assertThat(q.maxScore(EXAM_MARKS)).isEqualByComparingTo("1");
        }

        @Test
        void questionMarksOverrideTakesPrecedenceOverExamDefault() {
            Question q = Question.create(TENANT, EXAM, "q", QuestionType.MCQ_SINGLE, singleOptions(),
                    null, new BigDecimal("4"), 1);

            assertThat(q.scoreAnswer(List.of("B"), EXAM_MARKS)).isEqualByComparingTo("4");
            assertThat(q.maxScore(EXAM_MARKS)).isEqualByComparingTo("4");
            assertThat(q.effectiveMarks(EXAM_MARKS)).isEqualByComparingTo("4");
        }

        @Test
        void multiChoiceScoresPerCorrectSelectionAndMaxIsCorrectCountTimesMarks() {
            Question q = Question.create(TENANT, EXAM, "q", QuestionType.MCQ_MULTI,
                    List.of(opt("A", true), opt("B", true), opt("C", true), opt("D", false)),
                    null, null, 1);

            assertThat(q.scoreAnswer(List.of("A", "C"), EXAM_MARKS)).isEqualByComparingTo("2");
            assertThat(q.scoreAnswer(List.of("A", "D"), EXAM_MARKS)).isEqualByComparingTo("1");
            assertThat(q.maxScore(EXAM_MARKS)).isEqualByComparingTo("3");
        }

        @Test
        void correctLabelsReflectTheAnswerKey() {
            assertThat(singleChoice().correctLabels()).containsExactly("B");
        }
    }

    @Nested
    class RevisionTests {

        @Test
        void reviseReplacesOptionsAndText() {
            Question q = singleChoice();

            q.revise("New text", QuestionType.TRUE_FALSE,
                    List.of(opt("A", false), opt("B", true)), 30, null);

            assertThat(q.getQuestionText()).isEqualTo("New text");
            assertThat(q.getQuestionType()).isEqualTo(QuestionType.TRUE_FALSE);
            assertThat(q.getOptions()).hasSize(2);
            assertThat(q.getTimeLimitSecs()).isEqualTo(30);
        }

        @Test
        void invalidReviseLeavesQuestionUnchanged() {
            Question q = singleChoice();

            assertCode(() -> q.revise("Changed", QuestionType.MCQ_SINGLE,
                    List.of(opt("A", true), opt("B", true)), null, null), "MCQ_SINGLE_NEEDS_ONE_CORRECT");

            assertThat(q.getQuestionText()).isEqualTo("What is 2+2?");
            assertThat(q.getOptions()).hasSize(4);
        }

        @Test
        void softDeleteDeactivatesQuestion() {
            Question q = singleChoice();

            q.softDelete();

            assertThat(q.isActive()).isFalse();
            assertThat(q.getStatus()).isEqualTo(QuestionStatus.DELETED);
        }

        @Test
        void setDisplayOrderUpdatesPosition() {
            Question q = singleChoice();

            q.setDisplayOrder(7);

            assertThat(q.getDisplayOrder()).isEqualTo(7);
        }

        @Test
        void optionsViewIsUnmodifiable() {
            List<QuestionOption> options = singleChoice().getOptions();

            assertThatThrownBy(options::clear).isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
