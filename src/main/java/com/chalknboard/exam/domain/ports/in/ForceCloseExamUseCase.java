package com.chalknboard.exam.domain.ports.in;

import java.util.UUID;

public interface ForceCloseExamUseCase {

    void forceClose(UUID examId, UUID adminId);
}
