package com.chalknboard.exam.domain.ports.in;

import com.chalknboard.exam.application.ExamResponse;
import com.chalknboard.exam.application.CreateExamCommand;

import java.util.UUID;

public interface CreateExamUseCase {

    ExamResponse create(CreateExamCommand command, UUID createdBy);
}
