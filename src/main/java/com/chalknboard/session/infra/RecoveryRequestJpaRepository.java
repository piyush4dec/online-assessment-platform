package com.chalknboard.session.infra;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface RecoveryRequestJpaRepository extends JpaRepository<RecoveryRequestEntity, UUID> {

    Optional<RecoveryRequestEntity> findByRecoveryToken(String recoveryToken);

    List<RecoveryRequestEntity> findByApprovedAtIsNull();
}
