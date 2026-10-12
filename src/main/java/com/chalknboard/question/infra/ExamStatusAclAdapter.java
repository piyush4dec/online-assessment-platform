package com.chalknboard.question.infra;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.question.domain.ExamEditabilityPort;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.util.Optional;
import java.util.UUID;

/** ACL adapter: reads exam status through the exam context's inbound port (tenant-checked there). */
class ExamStatusAclAdapter implements ExamEditabilityPort {

    private final GetExamUseCase exams;

    ExamStatusAclAdapter(GetExamUseCase exams) {
        this.exams = exams;
    }

    @Override
    public Optional<String> statusOf(UUID examId) {
        try {
            ExamResponse exam = exams.get(examId);
            return Optional.of(exam.status());
        } catch (ResourceNotFoundException notVisibleToThisTenant) {
            return Optional.empty();
        }
    }
}
