package com.chalknboard.session.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Outbound port for recovery requests. */
public interface RecoveryRequestRepository {

    RecoveryRequest save(RecoveryRequest request);

    Optional<RecoveryRequest> findByToken(String recoveryToken);

    List<RecoveryRequest> findPendingByExamId(UUID examId);
}
