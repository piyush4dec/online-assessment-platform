package com.chalknboard.result.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** JPA mapping for {@code candidate_results}. */
@Entity
@Table(name = "candidate_results")
class CandidateResultEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "candidate_id", nullable = false)
    private UUID candidateId;

    @Column(name = "total_score", nullable = false)
    private BigDecimal totalScore;

    @Column(name = "max_possible_score", nullable = false)
    private BigDecimal maxPossibleScore;

    @Column(name = "percentage", nullable = false)
    private BigDecimal percentage;

    @Column(name = "correct_count", nullable = false)
    private int correctCount;

    @Column(name = "incorrect_count", nullable = false)
    private int incorrectCount;

    @Column(name = "unanswered_count", nullable = false)
    private int unansweredCount;

    @Column(name = "time_taken_secs")
    private Integer timeTakenSecs;

    @Column(name = "rank")
    @Nullable
    private Integer rank;

    @Column(name = "percentile")
    @Nullable
    private BigDecimal percentile;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    @SuppressWarnings("NullAway")
    protected CandidateResultEntity() {
    }

    CandidateResultEntity(UUID id, UUID institutionId, UUID examId, UUID sessionId, UUID candidateId,
                          BigDecimal totalScore, BigDecimal maxPossibleScore, BigDecimal percentage,
                          int correctCount, int incorrectCount, int unansweredCount, Integer timeTakenSecs,
                          @Nullable Integer rank, @Nullable BigDecimal percentile, Instant computedAt) {
        this.id = id;
        this.institutionId = institutionId;
        this.examId = examId;
        this.sessionId = sessionId;
        this.candidateId = candidateId;
        this.totalScore = totalScore;
        this.maxPossibleScore = maxPossibleScore;
        this.percentage = percentage;
        this.correctCount = correctCount;
        this.incorrectCount = incorrectCount;
        this.unansweredCount = unansweredCount;
        this.timeTakenSecs = timeTakenSecs;
        this.rank = rank;
        this.percentile = percentile;
        this.computedAt = computedAt;
    }

    UUID getId() {
        return id;
    }

    UUID getInstitutionId() {
        return institutionId;
    }

    UUID getExamId() {
        return examId;
    }

    UUID getSessionId() {
        return sessionId;
    }

    UUID getCandidateId() {
        return candidateId;
    }

    BigDecimal getTotalScore() {
        return totalScore;
    }

    BigDecimal getMaxPossibleScore() {
        return maxPossibleScore;
    }

    BigDecimal getPercentage() {
        return percentage;
    }

    int getCorrectCount() {
        return correctCount;
    }

    int getIncorrectCount() {
        return incorrectCount;
    }

    int getUnansweredCount() {
        return unansweredCount;
    }

    Integer getTimeTakenSecs() {
        return timeTakenSecs;
    }

    @Nullable Integer getRank() {
        return rank;
    }

    @Nullable BigDecimal getPercentile() {
        return percentile;
    }

    Instant getComputedAt() {
        return computedAt;
    }
}
