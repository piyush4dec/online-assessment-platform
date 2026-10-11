package com.chalknboard.proctoring.infra;

import com.chalknboard.proctoring.domain.ActivityEvent;

/** Maps the {@link ActivityEvent} aggregate to and from its JPA entity. */
final class ActivityLogMapper {

    private ActivityLogMapper() {
    }

    static ActivityLogEntity toEntity(ActivityEvent event) {
        return new ActivityLogEntity(
                event.getId(),
                event.getInstitutionId(),
                event.getExamId(),
                event.getSessionId(),
                event.getActorId(),
                event.getActorType(),
                event.getEventType(),
                event.getEventData(),
                event.getOccurredAt());
    }

    static ActivityEvent toDomain(ActivityLogEntity entity) {
        return ActivityEvent.reconstitute(
                entity.getId(),
                entity.getInstitutionId(),
                entity.getExamId(),
                entity.getSessionId(),
                entity.getActorId(),
                entity.getActorType(),
                entity.getEventType(),
                entity.getEventData(),
                entity.getOccurredAt());
    }
}
