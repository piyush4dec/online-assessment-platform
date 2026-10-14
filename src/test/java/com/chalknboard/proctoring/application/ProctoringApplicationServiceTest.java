package com.chalknboard.proctoring.application;

import com.chalknboard.proctoring.application.internal.ProctoringApplicationService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.proctoring.domain.ActivityEvent;
import com.chalknboard.proctoring.domain.ActivityLogRepository;
import com.chalknboard.proctoring.domain.ActorType;
import com.chalknboard.proctoring.domain.EventType;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ProctoringApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    private final InMemoryActivityLog log = new InMemoryActivityLog();
    private final RecordingJobQueue jobs = new RecordingJobQueue();
    private final UUID institution = UUID.randomUUID();
    private final UUID exam = UUID.randomUUID();
    private final UUID session = UUID.randomUUID();

    private ProctoringApplicationService service() {
        return new ProctoringApplicationService(log, jobs, new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)),
                JsonMapper.builder().build());
    }

    @Test
    void logEnqueuesACandidateEventWithoutBlocking() {
        AuthPrincipal principal = candidate();

        service().log(session, new LogEventCommand(EventType.TAB_SWITCH_DETECTED, Map.of("count", 2)), principal);

        assertThat(log.events).isEmpty();
        assertThat(jobs.types).containsExactly(JobQueue.JobType.LOG_ACTIVITY_EVENT);
        Map<String, String> payload = jobs.payloads.get(0);
        assertThat(payload).containsEntry("institutionId", institution.toString())
                .containsEntry("examId", exam.toString())
                .containsEntry("sessionId", session.toString())
                .containsEntry("actorId", principal.subjectId().toString())
                .containsEntry("actorType", "CANDIDATE")
                .containsEntry("eventType", "TAB_SWITCH_DETECTED")
                .containsEntry("eventData", "{\"count\":2}");
    }

    @Test
    void logClassifiesAdminsAsAdmins() {
        AuthPrincipal admin = new AuthPrincipal(UUID.randomUUID(), UserRole.INSTITUTION_ADMIN, institution, "j", exam, session);

        service().log(session, new LogEventCommand(EventType.EXAM_PAUSED_BY_ADMIN, null), admin);

        assertThat(jobs.payloads.get(0)).containsEntry("actorType", "ADMIN");
    }

    @Test
    void logWithoutAnExamScopeIsRejected() {
        AuthPrincipal noExam = new AuthPrincipal(UUID.randomUUID(), UserRole.CANDIDATE, institution, "j", null, session);

        assertThatThrownBy(() -> service().log(session, new LogEventCommand(EventType.DISCONNECTED, null), noExam))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(jobs.types).isEmpty();
    }

    @Test
    void appendSyncWritesDirectlyWithTheServerClock() {
        service().appendSync(institution, exam, session, UUID.randomUUID(), ActorType.SYSTEM,
                EventType.AUTO_SUBMITTED, Map.of("reason", "timer"));

        assertThat(log.events).hasSize(1);
        ActivityEvent event = log.events.get(0);
        assertThat(event.getEventType()).isEqualTo(EventType.AUTO_SUBMITTED);
        assertThat(event.getActorType()).isEqualTo(ActorType.SYSTEM);
        assertThat(event.getOccurredAt()).isEqualTo(NOW);
        assertThat(jobs.types).isEmpty();
    }

    private AuthPrincipal candidate() {
        return new AuthPrincipal(UUID.randomUUID(), UserRole.CANDIDATE, institution, "j", exam, session);
    }

    static class InMemoryActivityLog implements ActivityLogRepository {

        final List<ActivityEvent> events = new ArrayList<>();

        @Override
        public void append(ActivityEvent event) {
            events.add(event);
        }
    }

    static class RecordingJobQueue implements JobQueue {

        final List<JobType> types = new ArrayList<>();
        final List<Map<String, String>> payloads = new ArrayList<>();

        @Override
        public void enqueue(JobType type, Map<String, String> payload) {
            types.add(type);
            payloads.add(Map.copyOf(payload));
        }
    }
}
