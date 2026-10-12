package com.chalknboard.question.infra;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.question.domain.ExamEditabilityPort;
import java.util.Optional;
import java.util.UUID;

/**
 * ACL adapter: reads exam status through the exam context's published {@link ExamQueryPort}, which is
 * tenant-scoped and depends only on the exam repository. It must not read through the exam
 * orchestrator ({@code GetExamUseCase}): that would recreate the exam → question → exam cycle.
 */
class ExamStatusAclAdapter implements ExamEditabilityPort {

    private final ExamQueryPort exams;

    ExamStatusAclAdapter(ExamQueryPort exams) {
        this.exams = exams;
    }

    @Override
    public Optional<String> statusOf(UUID examId) {
        return exams.statusForCurrentTenant(examId).map(Enum::name);
    }
}
