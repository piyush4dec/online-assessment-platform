package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.Exam;
import com.chalknboard.exam.domain.ExamRepository;
import com.chalknboard.exam.domain.ExamState;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the exam repository port. Operates on entities, returns domain. */
class ExamJpaAdapter implements ExamRepository {

    private final ExamJpaRepository jpa;

    ExamJpaAdapter(ExamJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Exam save(Exam exam) {
        ExamEntity saved = jpa.save(ExamMapper.toEntity(exam));
        return ExamMapper.toDomain(saved);
    }

    @Override
    public Optional<Exam> findById(UUID id) {
        return jpa.findById(id).map(ExamMapper::toDomain);
    }

    @Override
    public List<Exam> findByInstitution(UUID institutionId) {
        return jpa.findByInstitutionId(institutionId).stream().map(ExamMapper::toDomain).toList();
    }

    @Override
    public List<Exam> findByStatusIn(Collection<ExamState> statuses) {
        return jpa.findByStatusIn(statuses).stream().map(ExamMapper::toDomain).toList();
    }
}
