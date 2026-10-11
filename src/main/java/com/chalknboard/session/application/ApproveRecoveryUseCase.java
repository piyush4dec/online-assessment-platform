package com.chalknboard.session.application;

import java.util.UUID;

/** Inbound port: admin approves a locked candidate's recovery, minting a one-shot token. */
public interface ApproveRecoveryUseCase {

    void approve(UUID sessionId, UUID adminId);
}
