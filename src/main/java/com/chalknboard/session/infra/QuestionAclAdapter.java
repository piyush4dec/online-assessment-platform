package com.chalknboard.session.infra;

import com.chalknboard.question.application.QuestionForCandidate;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.session.domain.QuestionPort;
import com.chalknboard.session.domain.SessionQuestion;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** ACL adapter over the question context's candidate-facing query port. */
class QuestionAclAdapter implements QuestionPort {

    private final QuestionQueryUseCase questions;

    QuestionAclAdapter(QuestionQueryUseCase questions) {
        this.questions = questions;
    }

    @Override
    public SessionQuestion getForCandidate(UUID examId, int idx, @Nullable Long seed, boolean shuffle) {
        return toSessionQuestion(questions.getForCandidate(examId, idx, seed, shuffle));
    }

    @Override
    public SessionQuestion getById(UUID examId, UUID questionId, int idx, int total, @Nullable Long seed, boolean shuffle) {
        return toSessionQuestion(questions.getById(examId, questionId, idx, total, seed, shuffle));
    }

    @Override
    public List<UUID> shuffleIds(List<UUID> ids, @Nullable Long seed) {
        return questions.shuffleIds(ids, seed);
    }

    private static SessionQuestion toSessionQuestion(QuestionForCandidate question) {
        return new SessionQuestion(
                question.id(),
                question.index(),
                question.total(),
                question.text(),
                question.type(),
                question.timeLimitSecs(),
                question.options().stream()
                        .map(o -> new SessionQuestion.Option(o.label(), o.text()))
                        .toList());
    }

    @Override
    public List<UUID> getAllActiveIds(UUID examId) {
        return questions.getAllActiveIds(examId);
    }

    @Override
    public int countActive(UUID examId) {
        return questions.countActive(examId);
    }
}
