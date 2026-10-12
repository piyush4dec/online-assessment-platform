package com.chalknboard.result.infra;

import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.result.domain.ResultExamConfig;
import com.chalknboard.result.domain.ResultExamPort;
import java.util.UUID;

/** ACL adapter over the exam context. Uses the tenant-free runtime read (the worker has no tenant). */
class ResultExamAclAdapter implements ResultExamPort {

    private final GetExamUseCase exams;

    ResultExamAclAdapter(GetExamUseCase exams) {
        this.exams = exams;
    }

    @Override
    public ResultExamConfig getConfig(UUID examId) {
        ExamConfig config = exams.getForRuntime(examId).config();
        return new ResultExamConfig(config.marksPerCorrect(), config.showCorrectAnswers());
    }

    @Override
    public String examName(UUID examId) {
        return exams.getForRuntime(examId).name();
    }

    @Override
    public void assertVisible(UUID examId) {
        // Tenant-scoped read: throws if the caller's tenant does not own the exam.
        exams.get(examId);
    }
}
