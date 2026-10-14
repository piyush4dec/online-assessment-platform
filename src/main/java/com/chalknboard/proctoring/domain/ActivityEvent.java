package com.chalknboard.proctoring.domain;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One immutable entry in the activity log. Pure domain type: there are deliberately no setters, and
 * persistence is handled by an infrastructure mapper and entity. The log is append-only.
 */
public class ActivityEvent {

    @Nullable private final Long id;
    private final UUID institutionId;
    private final UUID examId;
    @Nullable private final UUID sessionId;
    @Nullable private final UUID actorId;
    private final ActorType actorType;
    private final EventType eventType;
    private final Map<String, Object> eventData;
    private final Instant occurredAt;

    private ActivityEvent(@Nullable Long id, UUID institutionId, UUID examId, @Nullable UUID sessionId,
                          @Nullable UUID actorId,
                          ActorType actorType, EventType eventType, Map<String, Object> eventData,
                          Instant occurredAt) {
        this.id = id;
        this.institutionId = institutionId;
        this.examId = examId;
        this.sessionId = sessionId;
        this.actorId = actorId;
        this.actorType = actorType;
        this.eventType = eventType;
        this.eventData = eventData;
        this.occurredAt = occurredAt;
    }

    /** Records a new event. {@code now} is passed in so the caller (and tests) control the clock. */
    public static ActivityEvent of(UUID institutionId, UUID examId, @Nullable UUID sessionId,
                                   @Nullable UUID actorId,
                                   ActorType actorType, EventType eventType, Map<String, Object> data,
                                   Instant now) {
        return new ActivityEvent(null,
                Objects.requireNonNull(institutionId, "institutionId"),
                Objects.requireNonNull(examId, "examId"),
                sessionId, actorId,
                Objects.requireNonNull(actorType, "actorType"),
                Objects.requireNonNull(eventType, "eventType"),
                data == null ? Map.of() : Map.copyOf(data),
                Objects.requireNonNull(now, "now"));
    }

    /** Rebuilds the event from persisted state. Intended for infrastructure mappers only. */
    public static ActivityEvent reconstitute(@Nullable Long id, UUID institutionId, UUID examId,
                                             @Nullable UUID sessionId,
                                             @Nullable UUID actorId, ActorType actorType, EventType eventType,
                                             Map<String, Object> eventData, Instant occurredAt) {
        return new ActivityEvent(id, institutionId, examId, sessionId, actorId, actorType, eventType,
                eventData == null ? Map.of() : Map.copyOf(eventData), occurredAt);
    }

    public @Nullable Long getId() {
        return id;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public UUID getExamId() {
        return examId;
    }

    public @Nullable UUID getSessionId() {
        return sessionId;
    }

    public @Nullable UUID getActorId() {
        return actorId;
    }

    public ActorType getActorType() {
        return actorType;
    }

    public EventType getEventType() {
        return eventType;
    }

    public Map<String, Object> getEventData() {
        return eventData;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
