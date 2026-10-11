package com.chalknboard.question.application;

import java.util.UUID;

public interface RemoveQuestionUseCase {

    void remove(UUID examId, UUID questionId);
}
