package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.result.domain.ExamSummary;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamSummaryMapperTest {

    @Test
    void roundTripPreservesEveryAggregate() {
        ExamSummary summary = ExamSummary.reconstitute(UUID.randomUUID(), UUID.randomUUID(), 10, 4, 3, 6,
                new BigDecimal("7.50"), new BigDecimal("9.00"), new BigDecimal("5.00"),
                Instant.parse("2026-10-11T10:00:00Z"));

        ExamSummary mapped = ExamSummaryMapper.toDomain(ExamSummaryMapper.toEntity(summary, summary.id()));

        assertThat(mapped).isEqualTo(summary);
    }
}
