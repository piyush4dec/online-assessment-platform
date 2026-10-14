package com.chalknboard.result.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A scored attempt. The aggregate for the result context: created by {@link ExamResult#score}, then
 * ranked in place by {@link ExamResult#assignRanks}. Rank and percentile are the only mutable state,
 * and only the computation assigns them.
 */
public class CandidateResult {

    private final UUID id;
    private final UUID institutionId;
    private final UUID examId;
    private final UUID sessionId;
    private final UUID candidateId;
    private final Score score;
    private final ScoreBreakdown breakdown;
    private final Integer timeTakenSecs;
    private final Instant computedAt;
    @Nullable private Integer rank;
    @Nullable private BigDecimal percentile;

    private CandidateResult(UUID id, UUID institutionId, UUID examId, UUID sessionId, UUID candidateId,
                            Score score, ScoreBreakdown breakdown, Integer timeTakenSecs, Instant computedAt,
                            @Nullable Integer rank, @Nullable BigDecimal percentile) {
        this.id = id;
        this.institutionId = institutionId;
        this.examId = examId;
        this.sessionId = sessionId;
        this.candidateId = candidateId;
        this.score = score;
        this.breakdown = breakdown;
        this.timeTakenSecs = timeTakenSecs;
        this.computedAt = computedAt;
        this.rank = rank;
        this.percentile = percentile;
    }

    /** Scores a freshly computed attempt (no rank yet). */
    public static CandidateResult compute(UUID institutionId, UUID examId, UUID sessionId, UUID candidateId,
                                          Score score, ScoreBreakdown breakdown, Integer timeTakenSecs,
                                          Instant computedAt) {
        return new CandidateResult(UUID.randomUUID(), institutionId, examId, sessionId, candidateId, score,
                breakdown, timeTakenSecs, computedAt, null, null);
    }

    /** Rebuilds an already-persisted result. */
    public static CandidateResult reconstitute(UUID id, UUID institutionId, UUID examId, UUID sessionId,
                                               UUID candidateId, Score score, ScoreBreakdown breakdown,
                                               Integer timeTakenSecs, Instant computedAt, @Nullable Integer rank,
                                               @Nullable BigDecimal percentile) {
        return new CandidateResult(id, institutionId, examId, sessionId, candidateId, score, breakdown,
                timeTakenSecs, computedAt, rank, percentile);
    }

    void assignRank(int rank, BigDecimal percentile) {
        this.rank = rank;
        this.percentile = percentile;
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public UUID getExamId() {
        return examId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getCandidateId() {
        return candidateId;
    }

    public Score getScore() {
        return score;
    }

    public ScoreBreakdown getBreakdown() {
        return breakdown;
    }

    public Integer getTimeTakenSecs() {
        return timeTakenSecs;
    }

    public Instant getComputedAt() {
        return computedAt;
    }

    public @Nullable Integer getRank() {
        return rank;
    }

    public @Nullable BigDecimal getPercentile() {
        return percentile;
    }
}
