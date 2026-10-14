package com.chalknboard.result.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping for {@code exam_summary}. One row per exam. */
@Entity
@Table(name = "exam_summary")
class ExamSummaryEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "total_registered")
    private Integer totalRegistered;

    @Column(name = "total_started")
    private Integer totalStarted;

    @Column(name = "total_completed")
    private Integer totalCompleted;

    @Column(name = "total_not_started")
    private Integer totalNotStarted;

    @Column(name = "avg_score")
    private BigDecimal avgScore;

    @Column(name = "highest_score")
    private BigDecimal highestScore;

    @Column(name = "lowest_score")
    private BigDecimal lowestScore;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    @SuppressWarnings("NullAway")
    protected ExamSummaryEntity() {
    }

    ExamSummaryEntity(UUID id, UUID examId, Integer totalRegistered, Integer totalStarted,
                      Integer totalCompleted, Integer totalNotStarted, BigDecimal avgScore,
                      BigDecimal highestScore, BigDecimal lowestScore, Instant computedAt) {
        this.id = id;
        this.examId = examId;
        this.totalRegistered = totalRegistered;
        this.totalStarted = totalStarted;
        this.totalCompleted = totalCompleted;
        this.totalNotStarted = totalNotStarted;
        this.avgScore = avgScore;
        this.highestScore = highestScore;
        this.lowestScore = lowestScore;
        this.computedAt = computedAt;
    }

    UUID getId() {
        return id;
    }

    UUID getExamId() {
        return examId;
    }

    Integer getTotalRegistered() {
        return totalRegistered;
    }

    Integer getTotalStarted() {
        return totalStarted;
    }

    Integer getTotalCompleted() {
        return totalCompleted;
    }

    Integer getTotalNotStarted() {
        return totalNotStarted;
    }

    BigDecimal getAvgScore() {
        return avgScore;
    }

    BigDecimal getHighestScore() {
        return highestScore;
    }

    BigDecimal getLowestScore() {
        return lowestScore;
    }

    Instant getComputedAt() {
        return computedAt;
    }
}
