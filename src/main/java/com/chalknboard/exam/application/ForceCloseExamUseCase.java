package com.chalknboard.exam.application;

import java.util.UUID;

public interface ForceCloseExamUseCase {

    void forceClose(UUID examId, UUID adminId);
}
