package com.chalknboard.proctoring.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ActivityEventTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();

    @Test
    void ofRecordsAnUnsavedEvent() {
        ActivityEvent event = ActivityEvent.of(INSTITUTION, EXAM, UUID.randomUUID(), UUID.randomUUID(),
                ActorType.CANDIDATE, EventType.FULLSCREEN_EXITED, Map.of("reason", "blur"), NOW);

        assertThat(event.getId()).isNull();
        assertThat(event.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(event.getExamId()).isEqualTo(EXAM);
        assertThat(event.getActorType()).isEqualTo(ActorType.CANDIDATE);
        assertThat(event.getEventType()).isEqualTo(EventType.FULLSCREEN_EXITED);
        assertThat(event.getEventData()).containsEntry("reason", "blur");
        assertThat(event.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    void sessionAndActorMayBeAbsentForSystemEvents() {
        ActivityEvent event = ActivityEvent.of(INSTITUTION, EXAM, null, null,
                ActorType.SYSTEM, EventType.AUTO_SUBMITTED, null, NOW);

        assertThat(event.getSessionId()).isNull();
        assertThat(event.getActorId()).isNull();
        assertThat(event.getEventData()).isEmpty();
    }

    @Test
    void eventDataIsDefensivelyCopied() {
        Map<String, Object> mutable = new HashMap<>();
        mutable.put("key", "value");
        ActivityEvent event = ActivityEvent.of(INSTITUTION, EXAM, null, null,
                ActorType.ADMIN, EventType.EXAM_PAUSED_BY_ADMIN, mutable, NOW);

        mutable.put("key", "changed");

        assertThat(event.getEventData()).containsEntry("key", "value");
        assertThatThrownBy(() -> event.getEventData().put("x", "y"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void requiredFieldsAreEnforced() {
        assertThatThrownBy(() -> ActivityEvent.of(null, EXAM, null, null,
                ActorType.SYSTEM, EventType.EXAM_STARTED, null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ActivityEvent.of(INSTITUTION, EXAM, null, null,
                null, EventType.EXAM_STARTED, null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ActivityEvent.of(INSTITUTION, EXAM, null, null,
                ActorType.SYSTEM, null, null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ActivityEvent.of(INSTITUTION, EXAM, null, null,
                ActorType.SYSTEM, EventType.EXAM_STARTED, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void reconstituteKeepsTheDatabaseAssignedId() {
        ActivityEvent event = ActivityEvent.reconstitute(42L, INSTITUTION, EXAM, UUID.randomUUID(),
                UUID.randomUUID(), ActorType.CANDIDATE, EventType.ANSWER_SUBMITTED, Map.of(), NOW);

        assertThat(event.getId()).isEqualTo(42L);
    }

    @Test
    void reconstituteToleratesNullData() {
        assertThatCode(() -> ActivityEvent.reconstitute(1L, INSTITUTION, EXAM, null, null,
                ActorType.SYSTEM, EventType.EXAM_STARTED, null, NOW))
                .doesNotThrowAnyException();
    }
}
