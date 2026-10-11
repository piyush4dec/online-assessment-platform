package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.Exam;
import com.chalknboard.exam.domain.ExamConfig;
import com.chalknboard.exam.domain.ExamWindow;

/** Translates between the pure {@link Exam} aggregate and its persistence entity. */
final class ExamMapper {

    private ExamMapper() {
    }

    static Exam toDomain(ExamEntity entity) {
        ExamWindow window = entity.getWindowStartAt() == null || entity.getWindowEndAt() == null
                ? null
                : new ExamWindow(entity.getWindowStartAt(), entity.getWindowEndAt());
        ExamConfig config = new ExamConfig(
                entity.getUmbrellaDurationSecs(),
                entity.getDefaultQuestionSecs(),
                entity.getMarksPerCorrect(),
                entity.isShowScoreToCandidate(),
                entity.isShowCorrectAnswers(),
                entity.isRandomizeQuestions(),
                entity.isRandomizeOptions(),
                entity.isAllowRecovery(),
                entity.getMaxRecoveryAttempts(),
                entity.getGraceWindowSecs(),
                entity.getDisconnectTimeoutSecs(),
                entity.isSendReminder());
        return Exam.reconstitute(
                entity.getId(),
                entity.getInstitutionId(),
                entity.getName(),
                entity.getExamType(),
                entity.getInstructions(),
                entity.getStatus(),
                window,
                config,
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static ExamEntity toEntity(Exam exam) {
        ExamWindow window = exam.getWindow();
        ExamConfig config = exam.getConfig();
        return new ExamEntity(
                exam.getId(),
                exam.getInstitutionId(),
                exam.getName(),
                exam.getExamType(),
                exam.getInstructions(),
                exam.getStatus(),
                window == null ? null : window.startAt(),
                window == null ? null : window.endAt(),
                config.umbrellaDurationSecs(),
                config.defaultQuestionSecs(),
                config.marksPerCorrect(),
                config.showScoreToCandidate(),
                config.showCorrectAnswers(),
                config.randomizeQuestions(),
                config.randomizeOptions(),
                config.allowRecovery(),
                config.maxRecoveryAttempts(),
                config.graceWindowSecs(),
                config.disconnectTimeoutSecs(),
                config.sendReminder(),
                exam.getCreatedBy(),
                exam.getCreatedAt(),
                exam.getUpdatedAt());
    }
}
