package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.ExamState;
import com.chalknboard.exam.domain.ExamType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Persistence shape of {@link com.chalknboard.exam.domain.Exam}. The domain's {@code ExamConfig} and
 * {@code ExamWindow} value objects are flattened into columns so they stay free of JPA annotations.
 */
@Entity
@Table(name = "exams")
class ExamEntity {

    @Id
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "exam_type", nullable = false)
    private ExamType examType;

    @Column(columnDefinition = "TEXT")
    private String instructions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExamState status;

    @Column(name = "window_start_at")
    private Instant windowStartAt;

    @Column(name = "window_end_at")
    private Instant windowEndAt;

    @Column(name = "umbrella_duration_secs", nullable = false)
    private int umbrellaDurationSecs;

    @Column(name = "default_question_secs", nullable = false)
    private int defaultQuestionSecs;

    @Column(name = "marks_per_correct", nullable = false)
    private BigDecimal marksPerCorrect;

    @Column(name = "show_score_to_candidate", nullable = false)
    private boolean showScoreToCandidate;

    @Column(name = "show_correct_answers", nullable = false)
    private boolean showCorrectAnswers;

    @Column(name = "randomize_questions", nullable = false)
    private boolean randomizeQuestions;

    @Column(name = "randomize_options", nullable = false)
    private boolean randomizeOptions;

    @Column(name = "allow_recovery", nullable = false)
    private boolean allowRecovery;

    @Column(name = "max_recovery_attempts", nullable = false)
    private int maxRecoveryAttempts;

    @Column(name = "grace_window_secs", nullable = false)
    private int graceWindowSecs;

    @Column(name = "disconnect_timeout_secs", nullable = false)
    private int disconnectTimeoutSecs;

    @Column(name = "send_reminder", nullable = false)
    private boolean sendReminder;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ExamEntity() {
    }

    ExamEntity(UUID id, UUID institutionId, String name, ExamType examType, String instructions,
               ExamState status, Instant windowStartAt, Instant windowEndAt, int umbrellaDurationSecs,
               int defaultQuestionSecs, BigDecimal marksPerCorrect, boolean showScoreToCandidate,
               boolean showCorrectAnswers, boolean randomizeQuestions, boolean randomizeOptions,
               boolean allowRecovery, int maxRecoveryAttempts, int graceWindowSecs,
               int disconnectTimeoutSecs, boolean sendReminder, UUID createdBy, Instant createdAt,
               Instant updatedAt) {
        this.id = id;
        this.institutionId = institutionId;
        this.name = name;
        this.examType = examType;
        this.instructions = instructions;
        this.status = status;
        this.windowStartAt = windowStartAt;
        this.windowEndAt = windowEndAt;
        this.umbrellaDurationSecs = umbrellaDurationSecs;
        this.defaultQuestionSecs = defaultQuestionSecs;
        this.marksPerCorrect = marksPerCorrect;
        this.showScoreToCandidate = showScoreToCandidate;
        this.showCorrectAnswers = showCorrectAnswers;
        this.randomizeQuestions = randomizeQuestions;
        this.randomizeOptions = randomizeOptions;
        this.allowRecovery = allowRecovery;
        this.maxRecoveryAttempts = maxRecoveryAttempts;
        this.graceWindowSecs = graceWindowSecs;
        this.disconnectTimeoutSecs = disconnectTimeoutSecs;
        this.sendReminder = sendReminder;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    UUID getId() {
        return id;
    }

    UUID getInstitutionId() {
        return institutionId;
    }

    String getName() {
        return name;
    }

    ExamType getExamType() {
        return examType;
    }

    String getInstructions() {
        return instructions;
    }

    ExamState getStatus() {
        return status;
    }

    Instant getWindowStartAt() {
        return windowStartAt;
    }

    Instant getWindowEndAt() {
        return windowEndAt;
    }

    int getUmbrellaDurationSecs() {
        return umbrellaDurationSecs;
    }

    int getDefaultQuestionSecs() {
        return defaultQuestionSecs;
    }

    BigDecimal getMarksPerCorrect() {
        return marksPerCorrect;
    }

    boolean isShowScoreToCandidate() {
        return showScoreToCandidate;
    }

    boolean isShowCorrectAnswers() {
        return showCorrectAnswers;
    }

    boolean isRandomizeQuestions() {
        return randomizeQuestions;
    }

    boolean isRandomizeOptions() {
        return randomizeOptions;
    }

    boolean isAllowRecovery() {
        return allowRecovery;
    }

    int getMaxRecoveryAttempts() {
        return maxRecoveryAttempts;
    }

    int getGraceWindowSecs() {
        return graceWindowSecs;
    }

    int getDisconnectTimeoutSecs() {
        return disconnectTimeoutSecs;
    }

    boolean isSendReminder() {
        return sendReminder;
    }

    UUID getCreatedBy() {
        return createdBy;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
