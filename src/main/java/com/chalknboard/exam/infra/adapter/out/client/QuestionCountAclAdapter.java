package com.chalknboard.exam.infra.adapter.out.client;

import com.chalknboard.exam.domain.ports.out.ExamDependencies.QuestionCountPort;
import com.chalknboard.question.application.QuestionQueryUseCase;
import java.util.UUID;

/** ACL adapter: exam publish validation counts questions via the question context. */
public class QuestionCountAclAdapter implements QuestionCountPort {

    private final QuestionQueryUseCase questions;

    public QuestionCountAclAdapter(QuestionQueryUseCase questions) {
        this.questions = questions;
    }

    @Override
    public int countActive(UUID examId) {
        return questions.countActive(examId);
    }
}
