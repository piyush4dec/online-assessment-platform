package com.chalknboard.session.infra;

import com.chalknboard.session.domain.RecoveryRequest;

/** Maps a {@link RecoveryRequest} to and from its JPA entity. */
final class RecoveryRequestMapper {

    private RecoveryRequestMapper() {
    }

    static RecoveryRequestEntity toEntity(RecoveryRequest request) {
        return new RecoveryRequestEntity(
                request.getId(),
                request.getSessionId(),
                request.getRequestedAt(),
                request.getApprovedAt(),
                request.getApprovedBy(),
                request.getRecoveryToken(),
                request.getTokenUsedAt(),
                request.getAttemptNumber());
    }

    static RecoveryRequest toDomain(RecoveryRequestEntity entity) {
        return RecoveryRequest.reconstitute(
                entity.getId(),
                entity.getSessionId(),
                entity.getRequestedAt(),
                entity.getApprovedAt(),
                entity.getApprovedBy(),
                entity.getRecoveryToken(),
                entity.getTokenUsedAt(),
                entity.getAttemptNumber());
    }
}
