package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.question.application.AnswerKeyView;
import com.chalknboard.question.application.QuestionForCandidate;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.result.domain.ResultQuestion;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResultQuestionAclAdapterTest {

    private static final UUID QUESTION = UUID.randomUUID();

    private final ResultQuestionAclAdapter adapter = new ResultQuestionAclAdapter(new FakeQuestions());

    @Test
    void mapsAnswerKeysIntoScoringInputs() {
        List<ResultQuestion> questions = adapter.getActiveQuestions(UUID.randomUUID());

        assertThat(questions).hasSize(1);
        ResultQuestion question = questions.get(0);
        assertThat(question.id()).isEqualTo(QUESTION);
        assertThat(question.type()).isEqualTo(QuestionType.MCQ_MULTI);
        assertThat(question.correctLabels()).containsExactlyInAnyOrder("A", "B");
        assertThat(question.marksOverride()).isEqualByComparingTo("2");
    }

    static class FakeQuestions implements QuestionQueryUseCase {

        @Override
        public QuestionForCandidate getForCandidate(UUID examId, int index, Long seed, boolean shuffleOptions) {
            throw new UnsupportedOperationException();
        }

        @Override
        public QuestionForCandidate getById(UUID examId, UUID questionId, int index, int total, Long seed,
                boolean shuffleOptions) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<UUID> shuffleIds(List<UUID> authoredOrderIds, Long seed) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<UUID> getAllActiveIds(UUID examId) {
            return List.of(QUESTION);
        }

        @Override
        public int countActive(UUID examId) {
            return 1;
        }

        @Override
        public List<AnswerKeyView> answerKeys(UUID examId) {
            return List.of(new AnswerKeyView(QUESTION, QuestionType.MCQ_MULTI, Set.of("A", "B"),
                    new BigDecimal("2")));
        }
    }
}
