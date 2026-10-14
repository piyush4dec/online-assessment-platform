package com.chalknboard.exam.application;

import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamConfig;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ExamResponse(
        UUID id,
        String name,
        String examType,
        String status,
        @Nullable String instructions,
        @Nullable Instant windowStartAt,
        @Nullable Instant windowEndAt,
        ExamConfig config,
        @Nullable Integer questionCount,
        @Nullable Integer candidateCount
) {

    public static ExamResponse from(Exam exam) {
        return from(exam, null, null);
    }

    public static ExamResponse from(Exam exam, @Nullable Integer questionCount, @Nullable Integer candidateCount) {
        return new ExamResponse(
                exam.getId(),
                exam.getName(),
                exam.getExamType().name(),
                exam.getStatus().name(),
                exam.getInstructions(),
                exam.getWindow() == null ? null : exam.getWindow().startAt(),
                exam.getWindow() == null ? null : exam.getWindow().endAt(),
                exam.getConfig(),
                questionCount,
                candidateCount);
    }
}
