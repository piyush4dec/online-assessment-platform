package com.chalknboard.result.domain;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An async report export. Created when an admin requests an export and advanced by the
 * {@code GENERATE_REPORT_CSV} handler: {@code PENDING -> RUNNING -> READY | FAILED}.
 */
public class ReportJob {

    private final UUID id;
    private final UUID examId;
    private final ReportType type;
    private final Instant createdAt;
    private ReportStatus status;
    @Nullable private String url;
    @Nullable private String errorMessage;
    @Nullable private Instant completedAt;

    private ReportJob(UUID id, UUID examId, ReportType type, ReportStatus status, @Nullable String url,
                      @Nullable String errorMessage, Instant createdAt, @Nullable Instant completedAt) {
        this.id = id;
        this.examId = examId;
        this.type = type;
        this.status = status;
        this.url = url;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
    }

    public static ReportJob request(UUID examId, ReportType type, Instant now) {
        return new ReportJob(UUID.randomUUID(), examId, type, ReportStatus.PENDING, null, null, now, null);
    }

    public static ReportJob reconstitute(UUID id, UUID examId, ReportType type, ReportStatus status,
                                         @Nullable String url, @Nullable String errorMessage, Instant createdAt,
                                         @Nullable Instant completedAt) {
        return new ReportJob(id, examId, type, status, url, errorMessage, createdAt, completedAt);
    }

    /** Marks the job as actively generating. Idempotent once it has already started. */
    public void start() {
        if (status == ReportStatus.PENDING) {
            status = ReportStatus.RUNNING;
        }
    }

    public void complete(String url, Instant now) {
        this.status = ReportStatus.READY;
        this.url = url;
        this.errorMessage = null;
        this.completedAt = now;
    }

    public void fail(@Nullable String errorMessage, Instant now) {
        this.status = ReportStatus.FAILED;
        this.errorMessage = errorMessage;
        this.completedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getExamId() {
        return examId;
    }

    public ReportType getType() {
        return type;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public @Nullable String getUrl() {
        return url;
    }

    public @Nullable String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public @Nullable Instant getCompletedAt() {
        return completedAt;
    }
}
