package com.chalknboard.session.infra;

import com.chalknboard.session.domain.RecoveryRequest;
import com.chalknboard.session.domain.RecoveryRequestRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the recovery-request repository port. */
class RecoveryRequestJpaAdapter implements RecoveryRequestRepository {

    private final RecoveryRequestJpaRepository jpa;

    RecoveryRequestJpaAdapter(RecoveryRequestJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public RecoveryRequest save(RecoveryRequest request) {
        RecoveryRequestEntity saved = jpa.save(RecoveryRequestMapper.toEntity(request));
        return RecoveryRequestMapper.toDomain(saved);
    }

    @Override
    public Optional<RecoveryRequest> findByToken(String recoveryToken) {
        return jpa.findByRecoveryToken(recoveryToken).map(RecoveryRequestMapper::toDomain);
    }

    @Override
    public List<RecoveryRequest> findPendingByExamId(UUID examId) {
        // recovery_requests has no exam_id; the application filters by the sessions it already owns.
        return jpa.findByApprovedAtIsNull().stream().map(RecoveryRequestMapper::toDomain).toList();
    }
}
