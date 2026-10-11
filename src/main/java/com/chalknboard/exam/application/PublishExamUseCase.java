package com.chalknboard.exam.application;

import java.util.UUID;

public interface PublishExamUseCase {

    ExamResponse publish(UUID examId);
}
