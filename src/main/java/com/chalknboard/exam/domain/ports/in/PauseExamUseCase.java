package com.chalknboard.exam.domain.ports.in;

import java.util.UUID;

public interface PauseExamUseCase {

    void pause(UUID examId, UUID adminId);
}
