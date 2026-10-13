package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.question.application.QuestionForCandidate;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.session.domain.SessionQuestion;
import com.chalknboard.shared.domain.QuestionType;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuestionAclAdapterTest {

    private final UUID exam = UUID.randomUUID();
    private final QuestionAclAdapter adapter = new QuestionAclAdapter(new FakeQuestions());

    @Test
    void mapsTheCandidateQuestionViewWithoutLeakingAnswers() {
        SessionQuestion question = adapter.getForCandidate(exam, 1, 42L, true);

        assertThat(question.id()).isEqualTo(FakeQuestions.QUESTION);
        assertThat(question.index()).isEqualTo(1);
        assertThat(question.total()).isEqualTo(3);
        assertThat(question.text()).isEqualTo("What is 2+2?");
        assertThat(question.type()).isEqualTo(QuestionType.MCQ_SINGLE);
        assertThat(question.timeLimitSecs()).isEqualTo(45);
        assertThat(question.options()).hasSize(2);
        assertThat(question.options().get(0).label()).isEqualTo("A");
        assertThat(question.options().get(0).text()).isEqualTo("Four");
    }

    @Test
    void idAndCountAreDelegated() {
        assertThat(adapter.getAllActiveIds(exam)).containsExactly(FakeQuestions.QUESTION);
        assertThat(adapter.countActive(exam)).isEqualTo(3);
    }

    static class FakeQuestions implements QuestionQueryUseCase {

        static final UUID QUESTION = UUID.randomUUID();

        @Override
        public QuestionForCandidate getForCandidate(UUID examId, int index, Long seed, boolean shuffleOptions) {
            return new QuestionForCandidate(QUESTION, index, 3, "What is 2+2?", QuestionType.MCQ_SINGLE, 45,
                    List.of(new QuestionForCandidate.Option("A", "Four"),
                            new QuestionForCandidate.Option("B", "Five")));
        }

        @Override
        public QuestionForCandidate getById(UUID examId, UUID questionId, int index, int total, Long seed,
                boolean shuffleOptions) {
            return new QuestionForCandidate(questionId, index, total, "What is 2+2?", QuestionType.MCQ_SINGLE, 45,
                    List.of(new QuestionForCandidate.Option("A", "Four"),
                            new QuestionForCandidate.Option("B", "Five")));
        }

        @Override
        public List<UUID> shuffleIds(List<UUID> authoredOrderIds, Long seed) {
            return authoredOrderIds;
        }

        @Override
        public List<UUID> getAllActiveIds(UUID examId) {
            return List.of(QUESTION);
        }

        @Override
        public int countActive(UUID examId) {
            return 3;
        }

        @Override
        public List<com.chalknboard.question.application.AnswerKeyView> answerKeys(UUID examId) {
            return List.of();
        }
    }
}
