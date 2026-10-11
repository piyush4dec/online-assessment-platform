package com.chalknboard.question.application;

import java.util.UUID;

public interface AddQuestionUseCase {

    QuestionResponse add(UUID examId, QuestionCommand command);
}
