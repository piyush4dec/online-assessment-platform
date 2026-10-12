package com.chalknboard.exam.domain.ports.in;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.application.dto.CreateExamCommand;

import java.util.UUID;

public interface CreateExamUseCase {

    ExamResponse create(CreateExamCommand command, UUID createdBy);
}
