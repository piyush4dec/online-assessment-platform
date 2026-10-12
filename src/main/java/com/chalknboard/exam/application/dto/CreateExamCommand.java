package com.chalknboard.exam.application.dto;

import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamType;
import com.chalknboard.exam.domain.model.ExamWindow;

public record CreateExamCommand(
        String name,
        ExamType examType,
        String instructions,
        ExamConfig config,
        ExamWindow window
) {
}
