package com.chalknboard.session.application;

import com.chalknboard.shared.domain.AuthPrincipal;
import java.util.UUID;

/** Inbound port: client resync of the current attempt. */
public interface GetSessionStatusUseCase {

    SessionStatusResponse status(UUID sessionId, AuthPrincipal principal);
}
