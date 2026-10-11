package com.chalknboard.exam.application;

import java.util.UUID;

public interface ResumeExamUseCase {

    void resume(UUID examId, UUID adminId);
}
