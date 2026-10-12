package com.chalknboard.exam.domain.ports.in;

import com.chalknboard.exam.application.dto.ExamResponse;

import com.chalknboard.exam.domain.model.ExamState;
import java.util.List;
import java.util.UUID;

public interface GetExamUseCase {

    ExamResponse get(UUID examId);

    List<ExamResponse> list(ExamState statusFilter);

    /**
     * Runtime read used by the session context's ACL. Unlike {@link #get(UUID)} it is not scoped to
     * the caller's tenant — the caller has already proved ownership of the exam via a candidate token.
     */
    ExamResponse getForRuntime(UUID examId);
}
