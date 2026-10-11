package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.Score;
import com.chalknboard.result.domain.ScoreBreakdown;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CandidateResultMapperTest {

    private static final Instant NOW = Instant.parse("2026-10-11T10:00:00Z");

    @Test
    void roundTripPreservesScoresBreakdownAndRanking() {
        CandidateResult result = CandidateResult.reconstitute(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new Score(new BigDecimal("7.00"), new BigDecimal("10.00"), new BigDecimal("70.00")),
                new ScoreBreakdown(7, 2, 1), 300, NOW, 3, new BigDecimal("80.00"));

        CandidateResult mapped = CandidateResultMapper.toDomain(CandidateResultMapper.toEntity(result, result.getId()));

        assertThat(mapped.getId()).isEqualTo(result.getId());
        assertThat(mapped.getInstitutionId()).isEqualTo(result.getInstitutionId());
        assertThat(mapped.getScore()).isEqualTo(result.getScore());
        assertThat(mapped.getBreakdown()).isEqualTo(result.getBreakdown());
        assertThat(mapped.getTimeTakenSecs()).isEqualTo(300);
        assertThat(mapped.getRank()).isEqualTo(3);
        assertThat(mapped.getPercentile()).isEqualByComparingTo("80.00");
        assertThat(mapped.getComputedAt()).isEqualTo(NOW);
    }

    @Test
    void aFreshlyComputedResultKeepsItsRankNullUntilAssigned() {
        CandidateResult result = CandidateResult.compute(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(),
                Score.compute(BigDecimal.ZERO, new BigDecimal("4")), new ScoreBreakdown(0, 0, 4), 0, NOW);

        CandidateResult mapped = CandidateResultMapper.toDomain(CandidateResultMapper.toEntity(result, result.getId()));

        assertThat(mapped.getRank()).isNull();
        assertThat(mapped.getPercentile()).isNull();
    }
}
