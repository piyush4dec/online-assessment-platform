package com.chalknboard.candidate.domain;

import com.chalknboard.shared.domain.Email;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Outbound port for candidate persistence. */
public interface CandidateRepository {

    ExamCandidate save(ExamCandidate candidate);

    Optional<ExamCandidate> findById(UUID id);

    Optional<ExamCandidate> findByTokenAndExam(String inviteToken, UUID examId);

    Optional<ExamCandidate> findByEmailAndExam(Email email, UUID examId);

    List<ExamCandidate> findByExamId(UUID examId);

    int countByExamId(UUID examId);

    boolean existsByEmailAndExam(Email email, UUID examId);
}
