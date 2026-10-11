package com.chalknboard.exam.application;

import java.util.UUID;

public interface CreateExamUseCase {

    ExamResponse create(CreateExamCommand command, UUID createdBy);
}
