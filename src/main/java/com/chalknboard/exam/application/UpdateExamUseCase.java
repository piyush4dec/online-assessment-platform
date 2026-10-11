package com.chalknboard.exam.application;

import java.util.UUID;

public interface UpdateExamUseCase {

    ExamResponse update(UUID examId, UpdateExamCommand command);
}
