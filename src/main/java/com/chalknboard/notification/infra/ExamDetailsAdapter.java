package com.chalknboard.notification.infra;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.notification.domain.ExamDetailsPort;
import java.util.UUID;

/**
 * ACL adapter over the exam context. Uses the tenant-free runtime read: the notification worker has
 * no request tenant, and the exam id already came from an authoritative job payload.
 */
class ExamDetailsAdapter implements ExamDetailsPort {

    private final GetExamUseCase exams;

    ExamDetailsAdapter(GetExamUseCase exams) {
        this.exams = exams;
    }

    @Override
    public ExamDetails details(UUID examId) {
        ExamResponse exam = exams.getForRuntime(examId);
        return new ExamDetails(exam.id(), exam.name(), exam.windowStartAt(), exam.windowEndAt());
    }
}
