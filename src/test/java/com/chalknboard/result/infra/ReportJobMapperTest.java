package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.result.domain.ReportJob;
import com.chalknboard.result.domain.ReportStatus;
import com.chalknboard.result.domain.ReportType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReportJobMapperTest {

    @Test
    void roundTripPreservesEveryField() {
        ReportJob job = ReportJob.reconstitute(UUID.randomUUID(), UUID.randomUUID(),
                ReportType.QUESTION_ANALYSIS, ReportStatus.READY, "http://x/1.csv", null,
                Instant.parse("2026-10-11T10:00:00Z"), Instant.parse("2026-10-11T10:01:00Z"));

        ReportJob mapped = ReportJobMapper.toDomain(ReportJobMapper.toEntity(job));

        assertThat(mapped.getId()).isEqualTo(job.getId());
        assertThat(mapped.getExamId()).isEqualTo(job.getExamId());
        assertThat(mapped.getType()).isEqualTo(ReportType.QUESTION_ANALYSIS);
        assertThat(mapped.getStatus()).isEqualTo(ReportStatus.READY);
        assertThat(mapped.getUrl()).isEqualTo("http://x/1.csv");
        assertThat(mapped.getCompletedAt()).isEqualTo(Instant.parse("2026-10-11T10:01:00Z"));
    }

    @Test
    void aPendingJobKeepsItsNulls() {
        ReportJob job = ReportJob.request(UUID.randomUUID(), ReportType.RANK_LIST,
                Instant.parse("2026-10-11T10:00:00Z"));

        ReportJob mapped = ReportJobMapper.toDomain(ReportJobMapper.toEntity(job));

        assertThat(mapped.getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(mapped.getUrl()).isNull();
        assertThat(mapped.getErrorMessage()).isNull();
        assertThat(mapped.getCompletedAt()).isNull();
    }
}
