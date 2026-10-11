package com.chalknboard.session.application;

import com.chalknboard.shared.domain.AuthPrincipal;
import java.util.UUID;

/** Inbound port: candidate ends the exam early (or a timer fires). */
public interface AutoSubmitUseCase {

    void autoSubmit(UUID sessionId, AuthPrincipal principal);
}
