package com.chalknboard.result.application;

import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.ScoreBreakdown;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The candidate-facing result payload. */
public record CandidateResultResponse(
        UUID sessionId,
        UUID examId,
        UUID candidateId,
        BigDecimal totalScore,
        BigDecimal maxPossibleScore,
        BigDecimal percentage,
        int correctCount,
        int incorrectCount,
        int unansweredCount,
        Integer timeTakenSecs,
        @Nullable Integer rank,
        @Nullable BigDecimal percentile,
        Instant computedAt,
        boolean showCorrectAnswers
) {

    public static CandidateResultResponse from(CandidateResult result, boolean showCorrectAnswers) {
        ScoreBreakdown breakdown = result.getBreakdown();
        return new CandidateResultResponse(
                result.getSessionId(),
                result.getExamId(),
                result.getCandidateId(),
                result.getScore().total(),
                result.getScore().maxPossible(),
                result.getScore().percentage(),
                breakdown.correct(),
                breakdown.incorrect(),
                breakdown.unanswered(),
                result.getTimeTakenSecs(),
                result.getRank(),
                result.getPercentile(),
                result.getComputedAt(),
                showCorrectAnswers);
    }
}
