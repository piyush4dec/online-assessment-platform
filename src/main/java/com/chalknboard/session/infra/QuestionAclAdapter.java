package com.chalknboard.session.infra;

import com.chalknboard.question.application.QuestionForCandidate;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.session.domain.QuestionPort;
import com.chalknboard.session.domain.SessionQuestion;
import java.util.List;
import java.util.UUID;

/** ACL adapter over the question context's candidate-facing query port. */
class QuestionAclAdapter implements QuestionPort {

    private final QuestionQueryUseCase questions;

    QuestionAclAdapter(QuestionQueryUseCase questions) {
        this.questions = questions;
    }

    @Override
    public SessionQuestion getForCandidate(UUID examId, int idx, Long seed, boolean shuffle) {
        QuestionForCandidate question = questions.getForCandidate(examId, idx, seed, shuffle);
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
