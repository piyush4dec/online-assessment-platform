package com.chalknboard.proctoring.infra;

import com.chalknboard.proctoring.domain.ActivityEvent;
import com.chalknboard.proctoring.domain.ActivityLogRepository;
import com.chalknboard.proctoring.domain.ActorType;
import com.chalknboard.proctoring.domain.EventType;
import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Consumes {@code LOG_ACTIVITY_EVENT} jobs and persists them. Delivery is at-least-once, but the
 * activity log is append-only and each entry carries its own occurrence time, so a rare replay
 * duplicates an audit row rather than corrupting state.
 */
@Component
class ProctoringEventJobHandler implements JobHandler {

    private final ActivityLogRepository activityLog;
    private final ObjectMapper objectMapper;
    private final AppClock clock;

    ProctoringEventJobHandler(ActivityLogRepository activityLog, ObjectMapper objectMapper, AppClock clock) {
        this.activityLog = Objects.requireNonNull(activityLog);
        this.objectMapper = Objects.requireNonNull(objectMapper);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public JobType jobType() {
        return JobType.LOG_ACTIVITY_EVENT;
    }

    @Override
    @Transactional
    public void handle(Map<String, String> payload) {
        ActivityEvent event = ActivityEvent.of(
                UUID.fromString(payload.get("institutionId")),
                UUID.fromString(payload.get("examId")),
                uuidOrNull(payload.get("sessionId")),
                uuidOrNull(payload.get("actorId")),
                ActorType.valueOf(Objects.requireNonNull(payload.get("actorType"), "missing field: actorType")),
                EventType.valueOf(Objects.requireNonNull(payload.get("eventType"), "missing field: eventType")),
                readData(payload.get("eventData")),
                clock.now());
        activityLog.append(event);
    }

    private static @org.jspecify.annotations.Nullable UUID uuidOrNull(@org.jspecify.annotations.Nullable String value) {
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readData(@org.jspecify.annotations.Nullable String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return (Map<String, Object>) objectMapper.readValue(json, Map.class);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Corrupt eventData payload", ex);
        }
    }
}
