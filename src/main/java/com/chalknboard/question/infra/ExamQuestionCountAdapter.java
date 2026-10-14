package com.chalknboard.question.infra;

import com.chalknboard.exam.domain.ports.out.ExamDependencies.QuestionCountPort;
import com.chalknboard.question.application.QuestionQueryUseCase;
import java.util.UUID;

/**
 * ACL adapter owned by the question context: serves the exam context's publish validation by
 * counting questions through this context's inbound query port. Lives here (not in exam) so the
 * module dependency points one way — question already reads exam state; exam must not also
 * reach into question.
 */
class ExamQuestionCountAdapter implements QuestionCountPort {

    private final QuestionQueryUseCase questions;

    ExamQuestionCountAdapter(QuestionQueryUseCase questions) {
        this.questions = questions;
    }

    @Override
    public int countActive(UUID examId) {
        return questions.countActive(examId);
    }
}
