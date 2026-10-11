package com.chalknboard.result.infra;

import com.chalknboard.result.domain.ReportJob;

/** Maps a {@link ReportJob} to and from its JPA entity. */
final class ReportJobMapper {

    private ReportJobMapper() {
    }

    static ReportJobEntity toEntity(ReportJob job) {
        return new ReportJobEntity(
                job.getId(),
                job.getExamId(),
                job.getType(),
                job.getStatus(),
                job.getUrl(),
                job.getErrorMessage(),
                job.getCreatedAt(),
                job.getCompletedAt());
    }

    static ReportJob toDomain(ReportJobEntity entity) {
        return ReportJob.reconstitute(
                entity.getId(),
                entity.getExamId(),
                entity.getReportType(),
                entity.getStatus(),
                entity.getUrl(),
                entity.getErrorMessage(),
                entity.getCreatedAt(),
                entity.getCompletedAt());
    }
}
