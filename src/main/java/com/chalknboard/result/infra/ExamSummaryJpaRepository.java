package com.chalknboard.result.infra;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ExamSummaryJpaRepository extends JpaRepository<ExamSummaryEntity, UUID> {

    Optional<ExamSummaryEntity> findByExamId(UUID examId);
}
