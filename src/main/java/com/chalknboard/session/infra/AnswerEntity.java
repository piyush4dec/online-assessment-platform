package com.chalknboard.session.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA mapping for {@code candidate_answers}. Insert-only; the unique key is {@code (session_id, question_id)}. */
@Entity
@Table(name = "candidate_answers")
class AnswerEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "selected_options", columnDefinition = "text[]")
    private List<String> selectedOptions;

    @Column(name = "is_unanswered", nullable = false)
    private boolean unanswered;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "time_taken_ms")
    @org.jspecify.annotations.Nullable
    private Integer timeTakenMs;

    @SuppressWarnings("NullAway")
    protected AnswerEntity() {
    }

    AnswerEntity(UUID id, UUID sessionId, UUID questionId, List<String> selectedOptions,
                 boolean unanswered, Instant submittedAt, @org.jspecify.annotations.Nullable Integer timeTakenMs) {
        this.id = id;
        this.sessionId = sessionId;
        this.questionId = questionId;
        this.selectedOptions = selectedOptions;
        this.unanswered = unanswered;
        this.submittedAt = submittedAt;
        this.timeTakenMs = timeTakenMs;
    }

    UUID getId() {
        return id;
    }

    UUID getSessionId() {
        return sessionId;
    }

    UUID getQuestionId() {
        return questionId;
    }

    List<String> getSelectedOptions() {
        return selectedOptions;
    }

    boolean isUnanswered() {
        return unanswered;
    }

    Instant getSubmittedAt() {
        return submittedAt;
    }

    @org.jspecify.annotations.Nullable Integer getTimeTakenMs() {
        return timeTakenMs;
    }
}
