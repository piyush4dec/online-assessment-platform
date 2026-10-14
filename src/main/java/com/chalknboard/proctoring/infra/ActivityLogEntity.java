package com.chalknboard.proctoring.infra;

import com.chalknboard.proctoring.domain.ActorType;
import com.chalknboard.proctoring.domain.EventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/**
 * JPA mapping for the append-only {@code exam_activity_log} table. The primary key is a database
 * generated {@code BIGSERIAL}, so the entity keeps a surrogate {@code Long} id.
 */
@Entity
@Table(name = "exam_activity_log")
class ActivityLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Nullable
    private Long id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "session_id")
    @Nullable
    private UUID sessionId;

    @Column(name = "actor_id")
    @Nullable
    private UUID actorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false)
    private ActorType actorType;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private EventType eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "event_data", columnDefinition = "jsonb")
    private Map<String, Object> eventData;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @SuppressWarnings("NullAway")
    protected ActivityLogEntity() {
    }

    ActivityLogEntity(@Nullable Long id, UUID institutionId, UUID examId, @Nullable UUID sessionId,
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

    @Nullable Long getId() {
        return id;
    }

    UUID getInstitutionId() {
        return institutionId;
    }

    UUID getExamId() {
        return examId;
    }

    @Nullable UUID getSessionId() {
        return sessionId;
    }

    @Nullable UUID getActorId() {
        return actorId;
    }

    ActorType getActorType() {
        return actorType;
    }

    EventType getEventType() {
        return eventType;
    }

    Map<String, Object> getEventData() {
        return eventData;
    }

    Instant getOccurredAt() {
        return occurredAt;
    }
}
