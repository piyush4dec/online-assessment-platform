package com.chalknboard.result.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReportJobTest {

    private static final Instant NOW = Instant.parse("2026-10-11T10:00:00Z");
    private static final UUID EXAM = UUID.randomUUID();

    @Test
    void aNewRequestIsPending() {
        ReportJob job = ReportJob.request(EXAM, ReportType.RANK_LIST, NOW);

        assertThat(job.getId()).isNotNull();
        assertThat(job.getExamId()).isEqualTo(EXAM);
        assertThat(job.getType()).isEqualTo(ReportType.RANK_LIST);
        assertThat(job.getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(job.getUrl()).isNull();
        assertThat(job.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void startMovesPendingToRunningAndIsIdempotent() {
        ReportJob job = ReportJob.request(EXAM, ReportType.RANK_LIST, NOW);

        job.start();
        job.start();

        assertThat(job.getStatus()).isEqualTo(ReportStatus.RUNNING);
    }

    @Test
    void completeRecordsTheUrlAndReadyStatus() {
        ReportJob job = ReportJob.request(EXAM, ReportType.RANK_LIST, NOW);
        job.start();

        job.complete("http://reports/1.csv", NOW.plusSeconds(5));

        assertThat(job.getStatus()).isEqualTo(ReportStatus.READY);
        assertThat(job.getUrl()).isEqualTo("http://reports/1.csv");
        assertThat(job.getCompletedAt()).isEqualTo(NOW.plusSeconds(5));
    }

    @Test
    void failRecordsTheMessage() {
        ReportJob job = ReportJob.request(EXAM, ReportType.QUESTION_ANALYSIS, NOW);
        job.start();

        job.fail("boom", NOW.plusSeconds(5));

        assertThat(job.getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(job.getErrorMessage()).isEqualTo("boom");
        assertThat(job.getCompletedAt()).isEqualTo(NOW.plusSeconds(5));
    }
}
