package com.chalknboard.session.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One answer within a session. Created only by {@link ExamSession} (or an infrastructure mapper when
 * rebuilding from the database), and never mutated afterwards. Answers are insert-only.
 */
public class CandidateAnswer {

    private final UUID id;
    private final UUID sessionId;
    private final UUID questionId;
    private final List<String> selectedOptions;
    private final boolean unanswered;
    private final Instant submittedAt;
    @Nullable private final Integer timeTakenMs;

    private CandidateAnswer(UUID id, UUID sessionId, UUID questionId, List<String> selectedOptions,
                            boolean unanswered, Instant submittedAt, @Nullable Integer timeTakenMs) {
        this.id = Objects.requireNonNull(id);
        this.sessionId = Objects.requireNonNull(sessionId);
        this.questionId = Objects.requireNonNull(questionId);
        this.selectedOptions = selectedOptions == null ? List.of() : List.copyOf(selectedOptions);
        this.unanswered = unanswered;
        this.submittedAt = Objects.requireNonNull(submittedAt);
        this.timeTakenMs = timeTakenMs;
    }

    static CandidateAnswer answered(UUID sessionId, UUID questionId, List<String> options,
                                    int timeTakenMs, Instant now) {
        return new CandidateAnswer(UUID.randomUUID(), sessionId, questionId, options, false, now, timeTakenMs);
    }

    static CandidateAnswer unanswered(UUID sessionId, UUID questionId, Instant now) {
        return new CandidateAnswer(UUID.randomUUID(), sessionId, questionId, List.of(), true, now, null);
    }

    /** Rebuilds the answer from persisted state. Intended for infrastructure mappers only. */
    public static CandidateAnswer reconstitute(UUID id, UUID sessionId, UUID questionId,
                                               List<String> selectedOptions, boolean unanswered,
                                               Instant submittedAt, @Nullable Integer timeTakenMs) {
        return new CandidateAnswer(id, sessionId, questionId, selectedOptions, unanswered, submittedAt, timeTakenMs);
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getQuestionId() {
        return questionId;
    }

    public List<String> getSelectedOptions() {
        return selectedOptions;
    }

    public boolean isUnanswered() {
        return unanswered;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public @Nullable Integer getTimeTakenMs() {
        return timeTakenMs;
    }
}
