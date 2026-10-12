package com.chalknboard.exam.domain.ports.in;

import java.util.UUID;

public interface PublishExamUseCase {

    void publish(UUID examId);
}
