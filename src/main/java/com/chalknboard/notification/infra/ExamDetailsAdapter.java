package com.chalknboard.notification.infra;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.ExamRuntimeView;
import com.chalknboard.notification.domain.ExamDetailsPort;
import java.util.UUID;

/**
 * ACL adapter over the exam context. Uses the tenant-free {@link ExamQueryPort} runtime view: the
 * notification worker has no request tenant, and the exam id already came from an authoritative job
 * payload.
 */
class ExamDetailsAdapter implements ExamDetailsPort {

    private final ExamQueryPort exams;

    ExamDetailsAdapter(ExamQueryPort exams) {
        this.exams = exams;
    }

    @Override
    public ExamDetails details(UUID examId) {
        ExamRuntimeView exam = exams.runtimeView(examId);
        return new ExamDetails(exam.id(), exam.name(), exam.windowStartAt(), exam.windowEndAt());
    }
}
