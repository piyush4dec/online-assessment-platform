package com.chalknboard.exam.domain.ports.in;

import java.util.UUID;

public interface ResumeExamUseCase {

    void resume(UUID examId, UUID adminId);
}
