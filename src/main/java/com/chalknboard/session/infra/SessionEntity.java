package com.chalknboard.session.infra;

import com.chalknboard.session.domain.SessionStatus;
import com.chalknboard.session.domain.SubmitReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** JPA mapping for {@code exam_sessions}. The aggregate's {@code SessionTimer} is flattened to two columns. */
@Entity
@Table(name = "exam_sessions")
class SessionEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "candidate_id", nullable = false)
    private UUID candidateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SessionStatus status;

    @Column(name = "question_seed")
    @Nullable
    private Long questionSeed;

    @Column(name = "current_question_idx", nullable = false)
    private int currentQuestionIdx;

    @Column(name = "umbrella_remaining_ms")
    private Long umbrellaRemainingMs;

    @Column(name = "started_at_ms")
    private Long startedAtMs;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    @Nullable
    private Instant completedAt;

    @Column(name = "disconnected_at")
    @Nullable
    private Instant disconnectedAt;

    @Column(name = "recovery_attempts_used", nullable = false)
    private int recoveryAttemptsUsed;

    @Enumerated(EnumType.STRING)
    @Column(name = "submit_reason")
    @Nullable
    private SubmitReason submitReason;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @SuppressWarnings("NullAway")
    protected SessionEntity() {
    }

    SessionEntity(UUID id, UUID institutionId, UUID examId, UUID candidateId, SessionStatus status,
                  @Nullable Long questionSeed, int currentQuestionIdx, Long umbrellaRemainingMs, Long startedAtMs,
                  Instant startedAt, @Nullable Instant completedAt, @Nullable Instant disconnectedAt,
                  int recoveryAttemptsUsed,
                  @Nullable SubmitReason submitReason, String ipAddress, String userAgent, Instant createdAt,
                  Instant updatedAt) {
        this.id = id;
        this.institutionId = institutionId;
        this.examId = examId;
        this.candidateId = candidateId;
        this.status = status;
        this.questionSeed = questionSeed;
        this.currentQuestionIdx = currentQuestionIdx;
        this.umbrellaRemainingMs = umbrellaRemainingMs;
        this.startedAtMs = startedAtMs;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.disconnectedAt = disconnectedAt;
        this.recoveryAttemptsUsed = recoveryAttemptsUsed;
        this.submitReason = submitReason;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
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

    UUID getCandidateId() {
        return candidateId;
    }

    SessionStatus getStatus() {
        return status;
    }

    @Nullable Long getQuestionSeed() {
        return questionSeed;
    }

    int getCurrentQuestionIdx() {
        return currentQuestionIdx;
    }

    Long getUmbrellaRemainingMs() {
        return umbrellaRemainingMs;
    }

    Long getStartedAtMs() {
        return startedAtMs;
    }

    Instant getStartedAt() {
        return startedAt;
    }

    @Nullable Instant getCompletedAt() {
        return completedAt;
    }

    @Nullable Instant getDisconnectedAt() {
        return disconnectedAt;
    }

    int getRecoveryAttemptsUsed() {
        return recoveryAttemptsUsed;
    }

    @Nullable SubmitReason getSubmitReason() {
        return submitReason;
    }

    String getIpAddress() {
        return ipAddress;
    }

    String getUserAgent() {
        return userAgent;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
