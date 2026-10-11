package com.chalknboard.proctoring.infra;

import com.chalknboard.proctoring.application.LogEventCommand;
import com.chalknboard.proctoring.application.LogProctoringEventUseCase;
import com.chalknboard.proctoring.domain.EventType;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.RequiresRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Candidate-reported proctoring events. The call is fire-and-forget: it is enqueued and answered
 * with {@code 202 Accepted}, so a slow audit write can never stall the exam.
 */
@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/events")
@RequiresRole(UserRole.CANDIDATE)
class ProctoringController {

    private final LogProctoringEventUseCase logEvent;

    ProctoringController(LogProctoringEventUseCase logEvent) {
        this.logEvent = logEvent;
    }

    record LogEventRequest(@NotNull EventType eventType, Map<String, Object> eventData) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    void log(@PathVariable UUID sessionId,
             @AuthenticationPrincipal AuthPrincipal principal,
             @Valid @RequestBody LogEventRequest request) {
        logEvent.log(sessionId, new LogEventCommand(request.eventType(), request.eventData()), principal);
    }
}
