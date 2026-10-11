package com.chalknboard.result.infra;

import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.result.domain.ResultQuestion;
import com.chalknboard.result.domain.ResultQuestionPort;
import java.util.List;
import java.util.UUID;

/** ACL adapter over the question context's scoring-input query. */
class ResultQuestionAclAdapter implements ResultQuestionPort {

    private final QuestionQueryUseCase questions;

    ResultQuestionAclAdapter(QuestionQueryUseCase questions) {
        this.questions = questions;
    }

    @Override
    public List<ResultQuestion> getActiveQuestions(UUID examId) {
        return questions.answerKeys(examId).stream()
                .map(key -> new ResultQuestion(key.questionId(), key.type(), key.correctLabels(), key.marksOverride()))
                .toList();
    }
}
