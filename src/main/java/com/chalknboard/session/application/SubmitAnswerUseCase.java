package com.chalknboard.session.application;

import com.chalknboard.shared.domain.AuthPrincipal;
import java.util.UUID;

/** Inbound port: the answer hot path. */
public interface SubmitAnswerUseCase {

    SubmitAnswerResponse submit(UUID sessionId, SubmitAnswerCommand command, AuthPrincipal principal);
}
