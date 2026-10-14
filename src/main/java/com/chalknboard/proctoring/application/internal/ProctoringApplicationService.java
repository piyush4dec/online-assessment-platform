package com.chalknboard.proctoring.application.internal;

import com.chalknboard.proctoring.application.LogEventCommand;
import com.chalknboard.proctoring.application.LogProctoringEventUseCase;
import com.chalknboard.proctoring.domain.ActivityEvent;
import com.chalknboard.proctoring.domain.ActivityLogRepository;
import com.chalknboard.proctoring.domain.ActorType;
import com.chalknboard.proctoring.domain.EventType;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.JobQueue;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Records proctoring and lifecycle events.
 *
 * <p>Candidate-reported browser events travel through the job queue so the exam hot path is never
 * blocked by the audit log. Server-driven lifecycle events ({@link #appendSync}) are written
 * directly — those happen off the hot path and must not be lost.
 */
@Service
public class ProctoringApplicationService implements LogProctoringEventUseCase {

    private final ActivityLogRepository activityLog;
    private final JobQueue jobQueue;
    private final AppClock clock;
    private final ObjectMapper objectMapper;

    public ProctoringApplicationService(ActivityLogRepository activityLog, JobQueue jobQueue,
                                        AppClock clock, ObjectMapper objectMapper) {
        this.activityLog = Objects.requireNonNull(activityLog);
        this.jobQueue = Objects.requireNonNull(jobQueue);
        this.clock = Objects.requireNonNull(clock);
        this.objectMapper = Objects.requireNonNull(objectMapper);
    }

    @Override
    public void log(UUID sessionId, LogEventCommand command, AuthPrincipal principal) {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(command.eventType(), "eventType");
        Objects.requireNonNull(principal, "principal");
        UUID examId = principal.examId();
        if (examId == null) {
            throw new IllegalArgumentException("A proctoring event requires an exam-scoped principal");
        }

        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("institutionId", principal.institutionId().toString());
        payload.put("examId", examId.toString());
        payload.put("sessionId", sessionId.toString());
        payload.put("actorId", principal.subjectId().toString());
        payload.put("actorType", actorTypeFor(principal).name());
        payload.put("eventType", command.eventType().name());
        payload.put("eventData", writeJson(command.eventData()));
        jobQueue.enqueue(JobQueue.JobType.LOG_ACTIVITY_EVENT, payload);
    }

    /**
     * Writes a lifecycle event straight to the audit log. Used by the server for events such as
     * auto-submit and admin pause, which happen outside a candidate request.
     */
    @Transactional
    public void appendSync(UUID institutionId, UUID examId, UUID sessionId, UUID actorId,
                           ActorType actorType, EventType eventType, Map<String, Object> eventData) {
        Instant now = clock.now();
        activityLog.append(ActivityEvent.of(
                institutionId, examId, sessionId, actorId, actorType, eventType, eventData, now));
    }

    private static ActorType actorTypeFor(AuthPrincipal principal) {
        return principal.isCandidate() ? ActorType.CANDIDATE : ActorType.ADMIN;
    }

    private String writeJson(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(data);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("eventData is not serialisable", ex);
        }
    }
}
