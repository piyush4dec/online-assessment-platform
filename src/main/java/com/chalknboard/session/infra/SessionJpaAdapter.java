package com.chalknboard.session.infra;

import com.chalknboard.session.domain.ExamSession;
import com.chalknboard.session.domain.SessionRepository;
import com.chalknboard.session.domain.SessionStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the session repository port. Operates on entities, returns domain. */
class SessionJpaAdapter implements SessionRepository {

    private static final List<SessionStatus> ACTIVE = List.of(SessionStatus.IN_PROGRESS, SessionStatus.DISCONNECTED);

    private final SessionJpaRepository jpa;

    SessionJpaAdapter(SessionJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public ExamSession save(ExamSession session) {
        SessionEntity saved = jpa.save(SessionMapper.toEntity(session));
        return SessionMapper.toDomain(saved);
    }

    @Override
    public Optional<ExamSession> findById(UUID id) {
        return jpa.findById(id).map(SessionMapper::toDomain);
    }

    @Override
    public Optional<ExamSession> findByCandidateAndExam(UUID candidateId, UUID examId) {
        return jpa.findByCandidateIdAndExamId(candidateId, examId).map(SessionMapper::toDomain);
    }

    @Override
    public List<ExamSession> findByExamId(UUID examId) {
        return jpa.findByExamId(examId).stream().map(SessionMapper::toDomain).toList();
    }

    @Override
    public List<ExamSession> findActiveByExamId(UUID examId) {
        return jpa.findByExamIdAndStatusIn(examId, ACTIVE).stream().map(SessionMapper::toDomain).toList();
    }

    @Override
    public List<ExamSession> findByExamIdAndStatus(UUID examId, SessionStatus status) {
        return jpa.findByExamIdAndStatus(examId, status).stream().map(SessionMapper::toDomain).toList();
    }
}
