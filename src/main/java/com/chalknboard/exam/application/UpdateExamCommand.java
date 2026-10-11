package com.chalknboard.exam.application;

import com.chalknboard.exam.domain.ExamConfig;
import com.chalknboard.exam.domain.ExamWindow;

public record UpdateExamCommand(
        String name,
        String instructions,
        ExamConfig config,
        ExamWindow window
) {
}
