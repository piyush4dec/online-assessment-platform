package com.chalknboard.exam.domain.ports.in;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.application.dto.UpdateExamCommand;

import java.util.UUID;

public interface UpdateExamUseCase {

    ExamResponse update(UUID examId, UpdateExamCommand command);
}
