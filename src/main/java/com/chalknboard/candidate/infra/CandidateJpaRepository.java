package com.chalknboard.candidate.infra;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CandidateJpaRepository extends JpaRepository<CandidateEntity, UUID> {

    Optional<CandidateEntity> findByInviteTokenAndExamId(String inviteToken, UUID examId);

    Optional<CandidateEntity> findByEmailAndExamId(String email, UUID examId);

    List<CandidateEntity> findByExamId(UUID examId);

    int countByExamId(UUID examId);

    boolean existsByEmailAndExamId(String email, UUID examId);
}
