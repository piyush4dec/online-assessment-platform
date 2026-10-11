package com.chalknboard.question.application;

import java.util.UUID;
import java.util.List;

public interface ListQuestionsUseCase {

    List<QuestionResponse> list(UUID examId);
}
