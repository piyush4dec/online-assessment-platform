package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.ExamDependencies.QuestionCountPort;
import com.chalknboard.question.application.QuestionQueryUseCase;
import java.util.UUID;

/** ACL adapter: exam publish validation counts questions via the question context. */
class QuestionCountAclAdapter implements QuestionCountPort {

    private final QuestionQueryUseCase questions;

    QuestionCountAclAdapter(QuestionQueryUseCase questions) {
        this.questions = questions;
    }

    @Override
    public int countActive(UUID examId) {
        return questions.countActive(examId);
    }
}
