package com.chalknboard.proctoring.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.proctoring.domain.ActivityEvent;
import com.chalknboard.proctoring.domain.ActivityLogRepository;
import com.chalknboard.proctoring.domain.ActorType;
import com.chalknboard.proctoring.domain.EventType;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ProctoringEventJobHandlerTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    private final InMemoryActivityLog log = new InMemoryActivityLog();
    private final ProctoringEventJobHandler handler = new ProctoringEventJobHandler(log,
            JsonMapper.builder().build(), new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)));

    @Test
    void handlesTheLogActivityEventJobType() {
        assertThat(handler.jobType()).isEqualTo(JobType.LOG_ACTIVITY_EVENT);
    }

    @Test
    void handleAppendsTheParsedEvent() {
        UUID institution = UUID.randomUUID();
        UUID exam = UUID.randomUUID();
        UUID session = UUID.randomUUID();
        UUID actor = UUID.randomUUID();
        Map<String, String> payload = new HashMap<>();
        payload.put("institutionId", institution.toString());
        payload.put("examId", exam.toString());
        payload.put("sessionId", session.toString());
        payload.put("actorId", actor.toString());
        payload.put("actorType", "CANDIDATE");
        payload.put("eventType", "FULLSCREEN_EXITED");
        payload.put("eventData", "{\"reason\":\"blur\"}");

        handler.handle(payload);

        assertThat(log.events).hasSize(1);
        ActivityEvent event = log.events.get(0);
        assertThat(event.getInstitutionId()).isEqualTo(institution);
        assertThat(event.getExamId()).isEqualTo(exam);
        assertThat(event.getSessionId()).isEqualTo(session);
        assertThat(event.getActorId()).isEqualTo(actor);
        assertThat(event.getActorType()).isEqualTo(ActorType.CANDIDATE);
        assertThat(event.getEventType()).isEqualTo(EventType.FULLSCREEN_EXITED);
        assertThat(event.getEventData()).containsEntry("reason", "blur");
        assertThat(event.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    void handleToleratesAbsentIdsAndData() {
        Map<String, String> payload = Map.of(
                "institutionId", UUID.randomUUID().toString(),
                "examId", UUID.randomUUID().toString(),
                "actorType", "SYSTEM",
                "eventType", "EXAM_STARTED");

        handler.handle(payload);

        ActivityEvent event = log.events.get(0);
        assertThat(event.getSessionId()).isNull();
        assertThat(event.getActorId()).isNull();
        assertThat(event.getEventData()).isEmpty();
    }

    static class InMemoryActivityLog implements ActivityLogRepository {

        final List<ActivityEvent> events = new ArrayList<>();

        @Override
        public void append(ActivityEvent event) {
            events.add(event);
        }
    }
}
