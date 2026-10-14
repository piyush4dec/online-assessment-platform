package com.chalknboard.session.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Outbound port for the session aggregate. */
public interface SessionRepository {

    ExamSession save(ExamSession session);

    Optional<ExamSession> findById(UUID id);

    /** The single row per (candidate, exam); empty when the candidate never started. */
    Optional<ExamSession> findByCandidateAndExam(UUID candidateId, UUID examId);

    /** Every persisted session for the exam (a row only exists once a candidate has started). */
    List<ExamSession> findByExamId(UUID examId);

    /** Sessions that are still running or waiting to reconnect (IN_PROGRESS + DISCONNECTED). */
    List<ExamSession> findActiveByExamId(UUID examId);

    List<ExamSession> findByExamIdAndStatus(UUID examId, SessionStatus status);
}
