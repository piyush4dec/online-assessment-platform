package com.chalknboard.exam.application;

import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamWindow;
import org.jspecify.annotations.Nullable;

public record UpdateExamCommand(
        String name,
        @Nullable String instructions,
        ExamConfig config,
        @Nullable ExamWindow window
) {
}
