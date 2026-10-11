package com.chalknboard.proctoring.application;

import com.chalknboard.shared.domain.AuthPrincipal;
import java.util.UUID;

/** Inbound port: candidate-reported proctoring events (fire-and-forget). */
public interface LogProctoringEventUseCase {

    void log(UUID sessionId, LogEventCommand command, AuthPrincipal principal);
}
