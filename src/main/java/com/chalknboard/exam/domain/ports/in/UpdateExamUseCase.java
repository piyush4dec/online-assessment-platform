package com.chalknboard.exam.domain.ports.in;

import com.chalknboard.exam.application.ExamResponse;
import com.chalknboard.exam.application.UpdateExamCommand;

import java.util.UUID;

public interface UpdateExamUseCase {

    ExamResponse update(UUID examId, UpdateExamCommand command);
}
