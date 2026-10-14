package com.chalknboard.result.infra;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort.ExamRuntimeConfig;
import com.chalknboard.result.domain.ResultExamConfig;
import com.chalknboard.result.domain.ResultExamPort;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.util.UUID;

/**
 * ACL adapter over the exam context. Uses the tenant-free {@link ExamQueryPort} runtime view: the
 * scoring worker has no tenant. Admin report reads use the tenant-scoped status check for visibility.
 */
class ResultExamAclAdapter implements ResultExamPort {

    private final ExamQueryPort exams;

    ResultExamAclAdapter(ExamQueryPort exams) {
        this.exams = exams;
    }

    @Override
    public ResultExamConfig getConfig(UUID examId) {
        ExamRuntimeConfig config = exams.runtimeView(examId).config();
        return new ResultExamConfig(config.marksPerCorrect(), config.showCorrectAnswers());
    }

    @Override
    public String examName(UUID examId) {
        return exams.runtimeView(examId).name();
    }

    @Override
    public void assertVisible(UUID examId) {
        var unused = exams.statusForCurrentTenant(examId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", examId));
    }
}
