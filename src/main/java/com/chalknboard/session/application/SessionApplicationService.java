package com.chalknboard.session.application;

import com.chalknboard.auth.domain.JwtPort;
import com.chalknboard.session.domain.AnswerRecord;
import com.chalknboard.session.domain.AnswerRepository;
import com.chalknboard.session.domain.CandidatePort;
import com.chalknboard.session.domain.ExamRunState;
import com.chalknboard.session.domain.ExamSession;
import com.chalknboard.session.domain.ExamStatePort;
import com.chalknboard.session.domain.QuestionPort;
import com.chalknboard.session.domain.RecoveryRequest;
import com.chalknboard.session.domain.RecoveryRequestRepository;
import com.chalknboard.session.domain.SessionExamConfig;
import com.chalknboard.session.domain.SessionQuestion;
import com.chalknboard.session.domain.SessionRepository;
import com.chalknboard.session.domain.SessionStateStore;
import com.chalknboard.session.domain.SessionStatus;
import com.chalknboard.session.domain.SubmitReason;
import com.chalknboard.session.domain.VerifiedCandidate;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates the exam runner. All invariants live in {@link ExamSession}; this service only loads
 * the aggregate, calls its behaviour, and persists the result. Cross-context reads go through ACL
 * ports, never another context's repository.
 */
@Service
@Transactional
public class SessionApplicationService implements VerifySessionUseCase, StartExamUseCase,
        SubmitAnswerUseCase, AutoSubmitUseCase, ReconnectUseCase, GetSessionStatusUseCase,
        ApproveRecoveryUseCase, AutoSubmitAllUseCase, SessionResultSourceUseCase {

    private final SessionRepository sessionRepository;
    private final AnswerRepository answerRepository;
    private final RecoveryRequestRepository recoveryRequestRepository;
    private final SessionStateStore sessionStateStore;
    private final ExamStatePort examStatePort;
    private final CandidatePort candidatePort;
    private final QuestionPort questionPort;
    private final JwtPort jwtPort;
    private final JobQueue jobQueue;
    private final AppClock clock;

    public SessionApplicationService(SessionRepository sessionRepository, AnswerRepository answerRepository,
                                     RecoveryRequestRepository recoveryRequestRepository,
                                     SessionStateStore sessionStateStore, ExamStatePort examStatePort,
                                     CandidatePort candidatePort, QuestionPort questionPort, JwtPort jwtPort,
                                     JobQueue jobQueue, AppClock clock) {
        this.sessionRepository = Objects.requireNonNull(sessionRepository);
        this.answerRepository = Objects.requireNonNull(answerRepository);
        this.recoveryRequestRepository = Objects.requireNonNull(recoveryRequestRepository);
        this.sessionStateStore = Objects.requireNonNull(sessionStateStore);
        this.examStatePort = Objects.requireNonNull(examStatePort);
        this.candidatePort = Objects.requireNonNull(candidatePort);
        this.questionPort = Objects.requireNonNull(questionPort);
        this.jwtPort = Objects.requireNonNull(jwtPort);
        this.jobQueue = Objects.requireNonNull(jobQueue);
        this.clock = Objects.requireNonNull(clock);
    }

    // ── VERIFY ───────────────────────────────────────────────────
    @Override
    @Transactional(readOnly = true)
    public VerifySessionResponse verify(VerifySessionCommand command) {
        VerifiedCandidate candidate = candidatePort.verifyAndGet(
                command.inviteToken(), command.email(), command.examId());
        return new VerifySessionResponse(candidate.candidateId(), candidate.examId());
    }

    // ── START ────────────────────────────────────────────────────
    @Override
    public StartSessionResponse start(StartExamCommand command) {
        VerifiedCandidate candidate = candidatePort.verifyAndGet(
                command.inviteToken(), command.email(), command.examId());
        UUID examId = candidate.examId();
        examStatePort.requireLive(examId);
        SessionExamConfig config = examStatePort.getConfig(examId);

        // One-session enforcement: drop any stale hot state for this candidate/exam.
        sessionStateStore.delete(candidate.candidateId(), examId);

        long nowMs = clock.nowEpochMs();
        ExamSession session = ExamSession.begin(candidate.institutionId(), examId, candidate.candidateId(),
                (long) config.umbrellaDurationSecs() * 1000, config.randomizeQuestions(),
                command.ipAddress(), command.userAgent(), nowMs);

        sessionRepository.save(session);
        sessionStateStore.save(candidate.candidateId(), examId, session.toRedisState(),
                config.umbrellaDurationSecs());
        enqueueActivity(candidate.institutionId(), examId, session.getId(), candidate.candidateId(),
                "CANDIDATE", "EXAM_STARTED");

        SessionQuestion first = questionPort.getForCandidate(examId, 0, session.getQuestionSeed(),
                config.randomizeOptions());
        String token = jwtPort.generateCandidateToken(candidate.candidateId(), examId, session.getId(),
                candidate.institutionId());
        return new StartSessionResponse(session.getId(), token, first,
                session.getTimer().umbrellaRemainingMs(), config.defaultQuestionSecs());
    }

    // ── SUBMIT ANSWER (HOT PATH) ─────────────────────────────────
    @Override
    public SubmitAnswerResponse submit(UUID sessionId, SubmitAnswerCommand command, AuthPrincipal principal) {
        UUID candidateId = principal.subjectId();
        UUID examId = principal.examId();

        sessionStateStore.find(candidateId, examId)
                .orElseThrow(() -> new BusinessRuleException("SESSION_NOT_FOUND"));
        ExamRunState examState = examStatePort.getCurrentState(examId);

        ExamSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));

        AnswerRecord record = session.submitAnswer(command.questionId(), command.selectedOptions(),
                command.timeTakenMs(), clock.nowEpochMs(), examState == ExamRunState.PAUSED);

        sessionRepository.save(session);
        sessionStateStore.updateIndex(candidateId, examId, session.getCurrentQuestionIdx());
        sessionStateStore.updateTimer(candidateId, examId, record.remainingMs());
        enqueueActivity(session.getInstitutionId(), examId, sessionId, candidateId, "CANDIDATE",
                "ANSWER_SUBMITTED");

        int total = questionPort.countActive(examId);
        if (record.nextQuestionIdx() >= total) {
            triggerAutoSubmit(session, examId, SubmitReason.CANDIDATE);
            return new SubmitAnswerResponse(null, record.remainingMs(), true);
        }
        answerRepository.saveAll(session.drainPendingAnswers());
        SessionExamConfig config = examStatePort.getConfig(examId);
        SessionQuestion next = questionPort.getForCandidate(examId, record.nextQuestionIdx(),
                session.getQuestionSeed(), config.randomizeOptions());
        return new SubmitAnswerResponse(next, record.remainingMs(), false);
    }

    // ── AUTO-SUBMIT (candidate) ──────────────────────────────────
    @Override
    public void autoSubmit(UUID sessionId, AuthPrincipal principal) {
        ExamSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));
        triggerAutoSubmit(session, session.getExamId(), SubmitReason.CANDIDATE);
    }

    // ── RECONNECT ────────────────────────────────────────────────
    @Override
    public StartSessionResponse reconnect(UUID sessionId, AuthPrincipal principal) {
        ExamSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));

        if (!sessionStateStore.exists(session.getCandidateId(), session.getExamId())) {
            throw new BusinessRuleException("GRACE_WINDOW_EXPIRED");
        }
        long remaining = session.reconnect(clock.nowEpochMs());
        sessionRepository.save(session);

        SessionExamConfig config = examStatePort.getConfig(session.getExamId());
        sessionStateStore.save(session.getCandidateId(), session.getExamId(), session.toRedisState(),
                config.umbrellaDurationSecs());

        String token = jwtPort.generateCandidateToken(session.getCandidateId(), session.getExamId(),
                session.getId(), session.getInstitutionId());
        SessionQuestion current = questionPort.getForCandidate(session.getExamId(),
                session.getCurrentQuestionIdx(), session.getQuestionSeed(), config.randomizeOptions());
        return new StartSessionResponse(session.getId(), token, current, remaining,
                config.defaultQuestionSecs());
    }

    // ── STATUS ───────────────────────────────────────────────────
    @Override
    @Transactional(readOnly = true)
    public SessionStatusResponse status(UUID sessionId, AuthPrincipal principal) {
        ExamSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));
        SessionExamConfig config = examStatePort.getConfig(session.getExamId());
        int index = sessionStateStore.find(session.getCandidateId(), session.getExamId())
                .map(state -> state.currentQuestionIdx())
                .orElseGet(session::getCurrentQuestionIdx);
        SessionQuestion current = questionPort.getForCandidate(session.getExamId(), index,
                session.getQuestionSeed(), config.randomizeOptions());
        return new SessionStatusResponse(session.getId(), session.getStatus().name(),
                session.getTimer().computeRemaining(clock.nowEpochMs()), index, current);
    }

    // ── APPROVE RECOVERY (admin) ─────────────────────────────────
    @Override
    public void approve(UUID sessionId, UUID adminId) {
        ExamSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));
        SessionExamConfig config = examStatePort.getConfig(session.getExamId());

        String rawToken = UUID.randomUUID().toString();
        session.approveRecovery(adminId, config.maxRecoveryAttempts(), clock.nowEpochMs());
        RecoveryRequest recovery = RecoveryRequest.approve(sessionId, adminId, rawToken,
                session.getRecoveryAttemptsUsed(), clock.now());

        sessionRepository.save(session);
        recoveryRequestRepository.save(recovery);
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("sessionId", sessionId.toString());
        payload.put("rawToken", rawToken);
        payload.put("examId", session.getExamId().toString());
        candidatePort.contactOf(session.getCandidateId()).ifPresent(contact -> {
            payload.put("email", contact.email());
            payload.put("candidateName", contact.fullName());
        });
        jobQueue.enqueue(JobQueue.JobType.SEND_RECOVERY_EMAIL, payload);
    }

    // ── RESULT SOURCE (async results worker; no tenant context) ──

    @Override
    @Transactional(readOnly = true)
    public List<SessionResultView> completedSessions(UUID examId) {
        return sessionRepository.findByExamIdAndStatus(examId, SessionStatus.COMPLETED).stream()
                .map(session -> new SessionResultView(session.getId(), session.getCandidateId(),
                        session.getInstitutionId(), session.getStartedAt(), session.getCompletedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnswerView> answers(UUID sessionId) {
        return answerRepository.findBySessionId(sessionId).stream()
                .map(answer -> new AnswerView(answer.getQuestionId(),
                        answer.getSelectedOptions() == null ? List.of() : List.copyOf(answer.getSelectedOptions()),
                        answer.isUnanswered()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public int startedSessionCount(UUID examId) {
        return sessionRepository.findByExamId(examId).size();
    }

    // ── EXAM-DRIVEN LIFECYCLE ────────────────────────────────────

    @Override
    public void shiftTimers(UUID examId, long pauseElapsedMs) {
        long nowMs = clock.nowEpochMs();
        for (ExamSession session : sessionRepository.findActiveByExamId(examId)) {
            session.applyPauseShift(pauseElapsedMs, nowMs);
            sessionRepository.save(session);
            sessionStateStore.shiftStartedAt(session.getCandidateId(), session.getExamId(), pauseElapsedMs);
        }
    }

    @Override
    public void autoSubmitAll(UUID examId) {
        for (ExamSession session : sessionRepository.findActiveByExamId(examId)) {
            triggerAutoSubmit(session, examId, SubmitReason.FORCE_CLOSE);
        }
    }

    private void triggerAutoSubmit(ExamSession session, UUID examId, SubmitReason reason) {
        List<UUID> allIds = questionPort.getAllActiveIds(examId);
        Set<UUID> alreadyAnswered = new HashSet<>(answerRepository.findAnsweredQuestionIds(session.getId()));
        List<UUID> unansweredIds = allIds.stream().filter(id -> !alreadyAnswered.contains(id)).toList();
        session.autoSubmit(unansweredIds, reason, clock.nowEpochMs());
        sessionRepository.save(session);
        answerRepository.saveAll(session.drainPendingAnswers());
        sessionStateStore.delete(session.getCandidateId(), session.getExamId());
    }

    private void enqueueActivity(UUID institutionId, UUID examId, UUID sessionId, UUID actorId,
                                 String actorType, String eventType) {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("institutionId", institutionId.toString());
        payload.put("examId", examId.toString());
        payload.put("sessionId", sessionId.toString());
        payload.put("actorId", actorId.toString());
        payload.put("actorType", actorType);
        payload.put("eventType", eventType);
        jobQueue.enqueue(JobQueue.JobType.LOG_ACTIVITY_EVENT, payload);
    }
}
