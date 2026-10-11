package com.chalknboard.question.application;

import java.util.UUID;

public interface UpdateQuestionUseCase {

    QuestionResponse update(UUID examId, UUID questionId, QuestionCommand command);
}
