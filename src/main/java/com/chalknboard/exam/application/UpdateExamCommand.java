package com.chalknboard.exam.application;

import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamWindow;

public record UpdateExamCommand(
        String name,
        String instructions,
        ExamConfig config,
        ExamWindow window
) {
}
