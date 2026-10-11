package com.chalknboard.result.infra;

import com.chalknboard.result.domain.ExamSummary;
import java.util.UUID;

/** Maps an {@link ExamSummary} to and from its JPA entity. */
final class ExamSummaryMapper {

    private ExamSummaryMapper() {
    }

    static ExamSummaryEntity toEntity(ExamSummary summary, UUID id) {
        return new ExamSummaryEntity(
                id,
                summary.examId(),
                summary.totalRegistered(),
                summary.totalStarted(),
                summary.totalCompleted(),
                summary.totalNotStarted(),
                summary.avgScore(),
                summary.highestScore(),
                summary.lowestScore(),
                summary.computedAt());
    }

    static ExamSummary toDomain(ExamSummaryEntity entity) {
        return ExamSummary.reconstitute(
                entity.getId(),
                entity.getExamId(),
                entity.getTotalRegistered() == null ? 0 : entity.getTotalRegistered(),
                entity.getTotalStarted() == null ? 0 : entity.getTotalStarted(),
                entity.getTotalCompleted() == null ? 0 : entity.getTotalCompleted(),
                entity.getTotalNotStarted() == null ? 0 : entity.getTotalNotStarted(),
                entity.getAvgScore(),
                entity.getHighestScore(),
                entity.getLowestScore(),
                entity.getComputedAt());
    }
}
