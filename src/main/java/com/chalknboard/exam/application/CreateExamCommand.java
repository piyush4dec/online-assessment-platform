package com.chalknboard.exam.application;

import com.chalknboard.exam.domain.ExamConfig;
import com.chalknboard.exam.domain.ExamType;
import com.chalknboard.exam.domain.ExamWindow;

public record CreateExamCommand(
        String name,
        ExamType examType,
        String instructions,
        ExamConfig config,
        ExamWindow window
) {
}
