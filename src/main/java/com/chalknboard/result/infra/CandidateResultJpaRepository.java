package com.chalknboard.result.infra;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CandidateResultJpaRepository extends JpaRepository<CandidateResultEntity, UUID> {

    Optional<CandidateResultEntity> findBySessionId(UUID sessionId);

    List<CandidateResultEntity> findByExamId(UUID examId);
}
