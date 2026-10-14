package com.chalknboard.exam.domain.model;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/**
 * Exam aggregate. The lifecycle state machine lives here: every transition goes through
 * {@link #transitionTo(ExamState)}, so an illegal move is impossible to express from outside.
 * Pure domain type: persistence is handled by an infrastructure mapper and JPA entity.
 */
public class Exam {

    private static final Map<ExamState, Set<ExamState>> TRANSITIONS = Map.of(
            ExamState.DRAFT, Set.of(ExamState.PUBLISHED),
            ExamState.PUBLISHED, Set.of(ExamState.SCHEDULED, ExamState.ARCHIVED),
            ExamState.SCHEDULED, Set.of(ExamState.LIVE, ExamState.ARCHIVED),
            ExamState.LIVE, Set.of(ExamState.PAUSED, ExamState.COMPLETED),
            ExamState.PAUSED, Set.of(ExamState.LIVE, ExamState.COMPLETED),
            ExamState.COMPLETED, Set.of(ExamState.ARCHIVED),
            ExamState.ARCHIVED, Set.of());

    private final UUID id;
    private final UUID institutionId;
    private String name;
    private final ExamType examType;
    @Nullable private String instructions;
    private ExamState status;
    @Nullable private ExamWindow window;
    private ExamConfig config;
    private final UUID createdBy;
    private final Instant createdAt;
    private Instant updatedAt;

    private Exam(UUID id, UUID institutionId, String name, ExamType examType,
                 @Nullable String instructions,
                 ExamState status, @Nullable ExamWindow window, ExamConfig config, UUID createdBy,
                 Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.institutionId = institutionId;
        this.name = name;
        this.examType = examType;
        this.instructions = instructions;
        this.status = status;
        this.window = window;
        this.config = config;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Exam create(UUID institutionId, String name, ExamType type, @Nullable String instructions,
                              ExamConfig config, @Nullable ExamWindow window, UUID createdBy, Instant now) {
        return new Exam(UUID.randomUUID(), Objects.requireNonNull(institutionId, "institutionId"),
                requireName(name), Objects.requireNonNull(type, "type"), sanitise(instructions),
                ExamState.DRAFT, window, Objects.requireNonNull(config, "config"), createdBy, now, now);
    }

    /** Rebuilds the aggregate from persisted state. Intended for infrastructure mappers only. */
    public static Exam reconstitute(UUID id, UUID institutionId, String name, ExamType examType,
                                    @Nullable String instructions, ExamState status, @Nullable ExamWindow window,
                                    ExamConfig config, UUID createdBy, Instant createdAt, Instant updatedAt) {
        return new Exam(id, institutionId, name, examType, instructions, status, window, config,
                createdBy, createdAt, updatedAt);
    }

    /** Edits are allowed only while the exam is still a draft. */
    public void edit(String newName, @Nullable String newInstructions, ExamConfig newConfig, @Nullable ExamWindow newWindow, Instant now) {
        requireDraft("edit");
        this.name = requireName(newName);
        this.instructions = sanitise(newInstructions);
        this.config = Objects.requireNonNull(newConfig, "config");
        this.window = newWindow;
        this.updatedAt = now;
    }

    /**
     * Pre-conditions that need other aggregates (question and candidate counts) are checked by the
     * application service before this method is called.
     */
    public void publish(Instant now) {
        requireDraft("publish");
        if (window == null) {
            throw new BusinessRuleException("EXAM_SCHEDULE_NOT_SET");
        }
        if (window.startsBefore(now)) {
            throw new BusinessRuleException("EXAM_WINDOW_IN_PAST");
        }
        transitionTo(ExamState.PUBLISHED, now);
    }

    /** Advances PUBLISHED → SCHEDULED (within 24 h of start) → LIVE (window open). */
    public void activateIfDue(Instant now) {
        if (status == ExamState.PUBLISHED && window != null && window.opensWithin24hOf(now)) {
            transitionTo(ExamState.SCHEDULED, now);
        }
        if (status == ExamState.SCHEDULED && window != null && window.isOpenAt(now)) {
            transitionTo(ExamState.LIVE, now);
        }
    }

    public void pause(Instant now) {
        assertStatus(ExamState.LIVE, "pause");
        transitionTo(ExamState.PAUSED, now);
    }

    public void resume(Instant now) {
        assertStatus(ExamState.PAUSED, "resume");
        transitionTo(ExamState.LIVE, now);
    }

    /** Closes a live or paused exam. Used by both force-close and the scheduled auto-complete. */
    public void complete(Instant now) {
        if (status != ExamState.LIVE && status != ExamState.PAUSED) {
            throw new BusinessRuleException("EXAM_NOT_IN_STATE_LIVE");
        }
        transitionTo(ExamState.COMPLETED, now);
    }

    public void archive(Instant now) {
        assertStatus(ExamState.COMPLETED, "archive");
        transitionTo(ExamState.ARCHIVED, now);
    }

    public boolean isLive() {
        return status == ExamState.LIVE;
    }

    public boolean isEditable() {
        return status == ExamState.DRAFT;
    }

    /** True when the window has closed, so a LIVE exam should be completed by the scheduler. */
    public boolean isPastWindow(Instant now) {
        return window != null && window.hasEndedBy(now);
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

    public @Nullable ExamWindow getWindow() {
        return window;
    }

    public ExamConfig getConfig() {
        return config;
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

    private void transitionTo(ExamState target, Instant now) {
        if (!Objects.requireNonNull(TRANSITIONS.get(status), "No transitions defined for state: " + status).contains(target)) {
            throw new BusinessRuleException("INVALID_EXAM_STATE_TRANSITION", status + " → " + target + " is not allowed");
        }
        this.status = target;
        this.updatedAt = now;
    }

    private void requireDraft(String operation) {
        assertStatus(ExamState.DRAFT, operation);
    }

    private void assertStatus(ExamState expected, String operation) {
        if (status != expected) {
            throw new BusinessRuleException("EXAM_NOT_IN_STATE_" + expected.name(),
                    "Cannot " + operation + " an exam in state " + status);
        }
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("EXAM_NAME_REQUIRED");
        }
        return name.trim();
    }

    private static @Nullable String sanitise(@Nullable String html) {
        return html == null ? null : Jsoup.clean(html, Safelist.relaxed());
    }
}
