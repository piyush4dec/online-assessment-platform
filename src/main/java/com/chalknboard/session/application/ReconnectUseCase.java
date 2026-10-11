package com.chalknboard.session.application;

import com.chalknboard.shared.domain.AuthPrincipal;
import java.util.UUID;

/** Inbound port: resume a disconnected attempt inside the grace window. */
public interface ReconnectUseCase {

    StartSessionResponse reconnect(UUID sessionId, AuthPrincipal principal);
}
