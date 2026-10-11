package com.chalknboard.result.infra;

import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.Score;
import com.chalknboard.result.domain.ScoreBreakdown;
import java.util.UUID;

/** Maps a {@link CandidateResult} to and from its JPA entity. */
final class CandidateResultMapper {

    private CandidateResultMapper() {
    }

    static CandidateResultEntity toEntity(CandidateResult result, UUID id) {
        Score score = result.getScore();
        ScoreBreakdown breakdown = result.getBreakdown();
        return new CandidateResultEntity(
                id,
                result.getInstitutionId(),
                result.getExamId(),
                result.getSessionId(),
                result.getCandidateId(),
                score.total(),
                score.maxPossible(),
                score.percentage(),
                breakdown.correct(),
                breakdown.incorrect(),
                breakdown.unanswered(),
                result.getTimeTakenSecs(),
                result.getRank(),
                result.getPercentile(),
                result.getComputedAt());
    }

    static CandidateResult toDomain(CandidateResultEntity entity) {
        return CandidateResult.reconstitute(
                entity.getId(),
                entity.getInstitutionId(),
                entity.getExamId(),
                entity.getSessionId(),
                entity.getCandidateId(),
                new Score(entity.getTotalScore(), entity.getMaxPossibleScore(), entity.getPercentage()),
                new ScoreBreakdown(entity.getCorrectCount(), entity.getIncorrectCount(), entity.getUnansweredCount()),
                entity.getTimeTakenSecs(),
                entity.getComputedAt(),
                entity.getRank(),
                entity.getPercentile());
    }
}
