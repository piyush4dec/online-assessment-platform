package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.ExamState;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ExamJpaRepository extends JpaRepository<ExamEntity, UUID> {

    List<ExamEntity> findByInstitutionId(UUID institutionId);

    List<ExamEntity> findByStatusIn(Collection<ExamState> statuses);
}
