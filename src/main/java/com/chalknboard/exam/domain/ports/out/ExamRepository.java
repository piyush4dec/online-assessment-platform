package com.chalknboard.exam.domain.ports.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamState;
import java.util.UUID;

/** Outbound port for exam persistence. Tenant filtering is applied by the caller (application layer). */
public interface ExamRepository {

    Exam save(Exam exam);

    Optional<Exam> findById(UUID id);

    List<Exam> findByInstitution(UUID institutionId);

    /** Cross-tenant lookup used only by scheduled jobs. */
    List<Exam> findByStatusIn(Collection<ExamState> statuses);
}
