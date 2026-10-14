package com.chalknboard.session.infra;

import com.chalknboard.session.domain.SessionStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SessionJpaRepository extends JpaRepository<SessionEntity, UUID> {

    Optional<SessionEntity> findByCandidateIdAndExamId(UUID candidateId, UUID examId);

    List<SessionEntity> findByExamId(UUID examId);

    List<SessionEntity> findByExamIdAndStatusIn(UUID examId, Collection<SessionStatus> statuses);

    List<SessionEntity> findByExamIdAndStatus(UUID examId, SessionStatus status);
}
