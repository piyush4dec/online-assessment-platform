package com.chalknboard.exam.domain.ports.in;

import java.util.UUID;

public interface ArchiveExamUseCase {

    void archive(UUID examId);
}
