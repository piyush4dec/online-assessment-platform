package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.model.ExamType;
import com.chalknboard.shared.domain.TimerMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Persistence shape of {@link com.chalknboard.exam.domain.Exam}. The domain's {@code ExamConfig} and
 * {@code ExamWindow} value objects are flattened into columns so they stay free of JPA annotations.
 */
@Entity
@Table(name = "exams")
public class ExamEntity {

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
    @Nullable
    private String instructions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExamState status;

    @Column(name = "window_start_at")
    @Nullable
    private Instant windowStartAt;

    @Column(name = "window_end_at")
    @Nullable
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

    @Column(name = "show_answer_feedback", nullable = false)
    private boolean showAnswerFeedback;

    @Enumerated(EnumType.STRING)
    @Column(name = "timer_mode", nullable = false)
    private TimerMode timerMode;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @SuppressWarnings("NullAway")
    protected ExamEntity() {
    }

    ExamEntity(UUID id, UUID institutionId, String name, ExamType examType, @Nullable String instructions,
               ExamState status, @Nullable Instant windowStartAt, @Nullable Instant windowEndAt, int umbrellaDurationSecs,
               int defaultQuestionSecs, BigDecimal marksPerCorrect, boolean showScoreToCandidate,
               boolean showCorrectAnswers, boolean randomizeQuestions, boolean randomizeOptions,
               boolean allowRecovery, int maxRecoveryAttempts, int graceWindowSecs,
               int disconnectTimeoutSecs, boolean sendReminder, boolean showAnswerFeedback, TimerMode timerMode, UUID createdBy,
               Instant createdAt, Instant updatedAt) {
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
        this.showAnswerFeedback = showAnswerFeedback;
        this.timerMode = timerMode != null ? timerMode : TimerMode.QUESTION;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public String getName() {
        return name;
    }

    public ExamType getExamType() {
        return examType;
    }

    public @Nullable String getInstructions() {
        return instructions;
    }

    public ExamState getStatus() {
        return status;
    }

    public @Nullable Instant getWindowStartAt() {
        return windowStartAt;
    }

    public @Nullable Instant getWindowEndAt() {
        return windowEndAt;
    }

    public int getUmbrellaDurationSecs() {
        return umbrellaDurationSecs;
    }

    public int getDefaultQuestionSecs() {
        return defaultQuestionSecs;
    }

    public BigDecimal getMarksPerCorrect() {
        return marksPerCorrect;
    }

    public boolean isShowScoreToCandidate() {
        return showScoreToCandidate;
    }

    public boolean isShowCorrectAnswers() {
        return showCorrectAnswers;
    }

    public boolean isRandomizeQuestions() {
        return randomizeQuestions;
    }

    public boolean isRandomizeOptions() {
        return randomizeOptions;
    }

    public boolean isAllowRecovery() {
        return allowRecovery;
    }

    public int getMaxRecoveryAttempts() {
        return maxRecoveryAttempts;
    }

    public int getGraceWindowSecs() {
        return graceWindowSecs;
    }

    public int getDisconnectTimeoutSecs() {
        return disconnectTimeoutSecs;
    }

    public boolean isSendReminder() {
        return sendReminder;
    }

    public boolean isShowAnswerFeedback() {
        return showAnswerFeedback;
    }

    public TimerMode getTimerMode() {
        return timerMode != null ? timerMode : TimerMode.QUESTION;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
