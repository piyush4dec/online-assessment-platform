package com.chalknboard.proctoring.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.proctoring.domain.ActivityEvent;
import com.chalknboard.proctoring.domain.ActorType;
import com.chalknboard.proctoring.domain.EventType;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ActivityLogMapperTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();
    private static final UUID ACTOR = UUID.randomUUID();

    @Test
    void toEntityCopiesEveryColumn() {
        ActivityEvent event = ActivityEvent.of(INSTITUTION, EXAM, SESSION, ACTOR,
                ActorType.CANDIDATE, EventType.ANSWER_SUBMITTED, Map.of("questionId", "q1"), NOW);

        ActivityLogEntity entity = ActivityLogMapper.toEntity(event);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(entity.getExamId()).isEqualTo(EXAM);
        assertThat(entity.getSessionId()).isEqualTo(SESSION);
        assertThat(entity.getActorId()).isEqualTo(ACTOR);
        assertThat(entity.getActorType()).isEqualTo(ActorType.CANDIDATE);
        assertThat(entity.getEventType()).isEqualTo(EventType.ANSWER_SUBMITTED);
        assertThat(entity.getEventData()).containsEntry("questionId", "q1");
        assertThat(entity.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    void roundTripPreservesEveryField() {
        ActivityEvent original = ActivityEvent.of(INSTITUTION, EXAM, null, null,
                ActorType.SYSTEM, EventType.EXAM_FORCE_CLOSED, Map.of(), NOW);

        ActivityEvent mapped = ActivityLogMapper.toDomain(ActivityLogMapper.toEntity(original));

        assertThat(mapped.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(mapped.getExamId()).isEqualTo(EXAM);
        assertThat(mapped.getSessionId()).isNull();
        assertThat(mapped.getActorId()).isNull();
        assertThat(mapped.getActorType()).isEqualTo(ActorType.SYSTEM);
        assertThat(mapped.getEventType()).isEqualTo(EventType.EXAM_FORCE_CLOSED);
        assertThat(mapped.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    void toDomainRestoresTheGeneratedId() {
        ActivityLogEntity entity = new ActivityLogEntity(7L, INSTITUTION, EXAM, SESSION, ACTOR,
                ActorType.ADMIN, EventType.RECOVERY_APPROVED, Map.of("approvedBy", "admin"), NOW);

        assertThat(ActivityLogMapper.toDomain(entity).getId()).isEqualTo(7L);
    }
}
