package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.domain.CandidateRepository;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.shared.domain.Email;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the candidate repository port. Operates on entities, returns domain. */
class CandidateJpaAdapter implements CandidateRepository {

    private final CandidateJpaRepository jpa;

    CandidateJpaAdapter(CandidateJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public ExamCandidate save(ExamCandidate candidate) {
        CandidateEntity saved = jpa.save(CandidateMapper.toEntity(candidate));
        return CandidateMapper.toDomain(saved);
    }

    @Override
    public Optional<ExamCandidate> findById(UUID id) {
        return jpa.findById(id).map(CandidateMapper::toDomain);
    }

    @Override
    public Optional<ExamCandidate> findByTokenAndExam(String inviteToken, UUID examId) {
        return jpa.findByInviteTokenAndExamId(inviteToken, examId).map(CandidateMapper::toDomain);
    }

    @Override
    public Optional<ExamCandidate> findByEmailAndExam(Email email, UUID examId) {
        return jpa.findByEmailAndExamId(email.value(), examId).map(CandidateMapper::toDomain);
    }

    @Override
    public List<ExamCandidate> findByExamId(UUID examId) {
        return jpa.findByExamId(examId).stream().map(CandidateMapper::toDomain).toList();
    }

    @Override
    public int countByExamId(UUID examId) {
        return jpa.countByExamId(examId);
    }

    @Override
    public boolean existsByEmailAndExam(Email email, UUID examId) {
        return jpa.existsByEmailAndExamId(email.value(), examId);
    }
}
