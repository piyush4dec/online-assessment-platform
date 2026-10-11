package com.chalknboard.exam.application;

import java.util.UUID;

public interface PauseExamUseCase {

    void pause(UUID examId, UUID adminId);
}
