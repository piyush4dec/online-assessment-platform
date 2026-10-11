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
    private Instant completedAt;

    @Column(name = "disconnected_at")
    private Instant disconnectedAt;

    @Column(name = "recovery_attempts_used", nullable = false)
    private int recoveryAttemptsUsed;

    @Enumerated(EnumType.STRING)
    @Column(name = "submit_reason")
    private SubmitReason submitReason;

    @Column(name = "ip_address", columnDefinition = "inet")
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SessionEntity() {
    }

    SessionEntity(UUID id, UUID institutionId, UUID examId, UUID candidateId, SessionStatus status,
                  Long questionSeed, int currentQuestionIdx, Long umbrellaRemainingMs, Long startedAtMs,
                  Instant startedAt, Instant completedAt, Instant disconnectedAt, int recoveryAttemptsUsed,
                  SubmitReason submitReason, String ipAddress, String userAgent, Instant createdAt,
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

    Long getQuestionSeed() {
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

    Instant getCompletedAt() {
        return completedAt;
    }

    Instant getDisconnectedAt() {
        return disconnectedAt;
    }

    int getRecoveryAttemptsUsed() {
        return recoveryAttemptsUsed;
    }

    SubmitReason getSubmitReason() {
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
