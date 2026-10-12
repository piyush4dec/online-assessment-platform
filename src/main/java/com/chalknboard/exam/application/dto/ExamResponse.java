package com.chalknboard.exam.application.dto;

import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamConfig;
import java.time.Instant;
import java.util.UUID;

public record ExamResponse(
        UUID id,
        String name,
        String examType,
        String status,
        String instructions,
        Instant windowStartAt,
        Instant windowEndAt,
        ExamConfig config,
        Integer questionCount,
        Integer candidateCount
) {

    public static ExamResponse from(Exam exam) {
        return from(exam, null, null);
    }

    public static ExamResponse from(Exam exam, Integer questionCount, Integer candidateCount) {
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
