package com.chalknboard.result.infra;

import com.chalknboard.result.domain.ReportStatus;
import com.chalknboard.result.domain.ReportType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** JPA mapping for {@code report_jobs}. */
@Entity
@Table(name = "report_jobs")
class ReportJobEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 40)
    private ReportType reportType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReportStatus status;

    @Column(name = "url")
    @Nullable
    private String url;

    @Column(name = "error_message")
    @Nullable
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    @Nullable
    private Instant completedAt;

    @SuppressWarnings("NullAway")
    protected ReportJobEntity() {
    }

    ReportJobEntity(UUID id, UUID examId, ReportType reportType, ReportStatus status, @Nullable String url,
                    @Nullable String errorMessage, Instant createdAt, @Nullable Instant completedAt) {
        this.id = id;
        this.examId = examId;
        this.reportType = reportType;
        this.status = status;
        this.url = url;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
    }

    UUID getId() {
        return id;
    }

    UUID getExamId() {
        return examId;
    }

    ReportType getReportType() {
        return reportType;
    }

    ReportStatus getStatus() {
        return status;
    }

    @Nullable String getUrl() {
        return url;
    }

    @Nullable String getErrorMessage() {
        return errorMessage;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    @Nullable Instant getCompletedAt() {
        return completedAt;
    }
}
