package com.chalknboard.session.application.internal;

import com.chalknboard.auth.domain.ports.JwtPort;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.session.application.AnswerView;
import com.chalknboard.session.application.ApproveRecoveryUseCase;
import com.chalknboard.session.application.AutoSubmitAllUseCase;
import com.chalknboard.session.application.AutoSubmitUseCase;
import com.chalknboard.session.application.GetSessionStatusUseCase;
import com.chalknboard.session.application.ReconnectUseCase;
import com.chalknboard.session.application.SessionResultSourceUseCase;
import com.chalknboard.session.application.SessionResultView;
import com.chalknboard.session.application.SessionStatusResponse;
import com.chalknboard.session.application.StartExamCommand;
import com.chalknboard.session.application.StartExamUseCase;
import com.chalknboard.session.application.StartSessionResponse;
import com.chalknboard.session.application.SubmitAnswerCommand;
import com.chalknboard.session.application.SubmitAnswerResponse;
import com.chalknboard.session.application.SubmitAnswerUseCase;
import com.chalknboard.session.application.NavigateQuestionResponse;
import com.chalknboard.session.application.NavigateQuestionUseCase;
import com.chalknboard.session.application.VerifySessionCommand;
import com.chalknboard.session.application.VerifySessionResponse;
import com.chalknboard.session.application.VerifySessionUseCase;
import com.chalknboard.shared.domain.TimerMode;
import com.chalknboard.session.domain.AnswerRecord;
import com.chalknboard.session.domain.AnswerRepository;
import com.chalknboard.session.domain.CandidateAnswer;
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
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
        ApproveRecoveryUseCase, AutoSubmitAllUseCase, SessionResultSourceUseCase,
        NavigateQuestionUseCase {

    private final SessionRepository sessionRepository;
    private final AnswerRepository answerRepository;
    private final RecoveryRequestRepository recoveryRequestRepository;
    private final SessionStateStore sessionStateStore;
    private final ExamStatePort examStatePort;
    private final CandidatePort candidatePort;
    private final QuestionPort questionPort;
    private final JwtPort jwtPort;
    private static final int FEEDBACK_DEFAULT_CORRECT = -1; // not used
    private final com.chalknboard.question.application.QuestionQueryUseCase questionQuery;
    private final JobQueue jobQueue;
    private final AppClock clock;

    /** TTL for the per-exam question-id cache; a miss simply reloads from the database. */
    private static final long QUESTION_IDS_TTL_SECS = 6 * 60 * 60;

    private static final Logger log = LoggerFactory.getLogger(SessionApplicationService.class);

public SessionApplicationService(SessionRepository sessionRepository, AnswerRepository answerRepository,
                                      RecoveryRequestRepository recoveryRequestRepository,
                                      SessionStateStore sessionStateStore, ExamStatePort examStatePort,
                                      CandidatePort candidatePort, QuestionPort questionPort, JwtPort jwtPort,
                                       JobQueue jobQueue, AppClock clock,
                                       com.chalknboard.question.application.QuestionQueryUseCase questionQuery) {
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
        this.questionQuery = Objects.requireNonNull(questionQuery);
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
        // start is create-only (reconnect continues an existing session): a repeat start is a
        // client error, not a 500 from the UNIQUE(exam_id, candidate_id) backstop below.
        sessionRepository.findByCandidateAndExam(candidate.candidateId(), examId).ifPresent(existing -> {
            throw new BusinessRuleException("SESSION_ALREADY_STARTED",
                    "This candidate has already started this exam; reconnect to continue");
        });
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

        SessionQuestion first = loadQuestion(examId, 0, session.getQuestionSeed(),
                config.randomizeOptions());
        String token = jwtPort.generateCandidateToken(candidate.candidateId(), examId, session.getId(),
                candidate.institutionId());
        log.info("Session started sessionId={} examId={} candidateId={}", session.getId(), examId,
                candidate.candidateId());
        int total = questionPort.countActive(examId);
        return new StartSessionResponse(session.getId(), token, first,
                session.getTimer().umbrellaRemainingMs(), config.defaultQuestionSecs(),
                config.timerMode(), total);
    }

    // ── SUBMIT ANSWER (HOT PATH) ─────────────────────────────────
    @Override
    public SubmitAnswerResponse submit(UUID sessionId, SubmitAnswerCommand command, AuthPrincipal principal) {
        UUID candidateId = principal.subjectId();
        UUID examId = principal.examId();

        // Guard: throw if no hot state exists (session expired or never started).
        var unused = sessionStateStore.find(candidateId, examId)
                .orElseThrow(() -> new BusinessRuleException("SESSION_NOT_FOUND"));
        ExamRunState examState = examStatePort.getCurrentState(examId);

        ExamSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));

        AnswerRecord record = session.submitAnswer(command.questionId(), command.selectedOptions(),
                command.timeTakenMs(), clock.nowEpochMs(), examState == ExamRunState.PAUSED);

        sessionRepository.save(session);
        sessionStateStore.updateIndex(candidateId, examId, session.getCurrentQuestionIdx());
        sessionStateStore.updateTimer(candidateId, examId, record.remainingMs());
        if (command.selectedOptions() == null || command.selectedOptions().isEmpty()) {
            sessionStateStore.addSkipped(candidateId, examId, command.questionId());
        } else {
            sessionStateStore.addAnswered(candidateId, examId, command.questionId());
        }
        enqueueActivity(session.getInstitutionId(), examId, sessionId, candidateId, "CANDIDATE",
                "ANSWER_SUBMITTED");

        int total = questionIds(examId).size();
        if (record.nextQuestionIdx() >= total) {
            triggerAutoSubmit(session, examId, SubmitReason.CANDIDATE);
            log.info("Session completed sessionId={} examId={}", sessionId, examId);
            return new SubmitAnswerResponse(null, record.remainingMs(), true);
        }
        answerRepository.saveAll(session.drainPendingAnswers());
        SessionExamConfig config = examStatePort.getConfig(examId);
        SessionQuestion next = loadQuestion(examId, record.nextQuestionIdx(),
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

    // ── FREE NAVIGATE (EXAM timer mode) ─────────────────────────
    @Override
    public NavigateQuestionResponse navigate(UUID sessionId, int targetIndex, AuthPrincipal principal) {
        UUID candidateId = principal.subjectId();
        UUID examId = principal.examId();

        ExamSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamSession", sessionId));

        SessionExamConfig config = examStatePort.getConfig(examId);
        if (config.timerMode() != TimerMode.EXAM) {
            throw new BusinessRuleException("FREE_NAV_NOT_ALLOWED",
                    "Free navigation is only available when timer mode is EXAM");
        }
        int total = questionPort.countActive(examId);
        if (targetIndex < 0 || targetIndex >= total) {
            throw new BusinessRuleException("INVALID_QUESTION_INDEX",
                    "Question index " + targetIndex + " is out of range [0," + total + ")");
        }

        // In EXAM mode the authoritative live cursor is the Redis state, not the JPA entity.
        // The entity index is only updated on answer submit and at session end.
        sessionStateStore.updateIndex(candidateId, examId, targetIndex);

        SessionQuestion question = loadQuestion(examId, targetIndex, session.getQuestionSeed(),
                config.randomizeOptions());
        long remaining = session.getTimer().computeRemaining(clock.nowEpochMs());
        return new NavigateQuestionResponse(question, targetIndex, remaining);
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
        log.debug("Session reconnected sessionId={} examId={}", sessionId, session.getExamId());

        SessionExamConfig config = examStatePort.getConfig(session.getExamId());
        sessionStateStore.save(session.getCandidateId(), session.getExamId(), session.toRedisState(),
                config.umbrellaDurationSecs());

        String token = jwtPort.generateCandidateToken(session.getCandidateId(), session.getExamId(),
                session.getId(), session.getInstitutionId());
        SessionQuestion current = loadQuestion(session.getExamId(),
                session.getCurrentQuestionIdx(), session.getQuestionSeed(), config.randomizeOptions());
        int total = questionPort.countActive(session.getExamId());
        return new StartSessionResponse(session.getId(), token, current, remaining,
                config.defaultQuestionSecs(), config.timerMode(), total);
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
        SessionQuestion current = loadQuestion(session.getExamId(), index,
                session.getQuestionSeed(), config.randomizeOptions());
        ResolvedNavigatorState navigator = navigatorState(session);
        int total = questionPort.countActive(session.getExamId());
        return new SessionStatusResponse(session.getId(), session.getStatus().name(),
                session.getTimer().computeRemaining(clock.nowEpochMs()), index, current,
                sorted(navigator.answered()), sorted(navigator.skipped()),
                config.timerMode(), total);
    }

    /** Reads the navigator state from Redis, reseeding from PG when the cache has gone missing. */
    private ResolvedNavigatorState navigatorState(ExamSession session) {
        Set<UUID> answered = new java.util.HashSet<>(sessionStateStore.answeredIds(session.getCandidateId(), session.getExamId()));
        Set<UUID> skipped = new java.util.HashSet<>(sessionStateStore.skippedIds(session.getCandidateId(), session.getExamId()));
        if (session.getCurrentQuestionIdx() > 0 && answered.isEmpty() && skipped.isEmpty()) {
            for (CandidateAnswer answer : answerRepository.findBySessionId(session.getId())) {
                if (answer.isUnanswered() || answer.getSelectedOptions().isEmpty()) {
                    sessionStateStore.addSkipped(session.getCandidateId(), session.getExamId(), answer.getQuestionId());
                    skipped.add(answer.getQuestionId());
                } else {
                    sessionStateStore.addAnswered(session.getCandidateId(), session.getExamId(), answer.getQuestionId());
                    answered.add(answer.getQuestionId());
                }
            }
        }
        return new ResolvedNavigatorState(java.util.Collections.unmodifiableSet(answered),
                java.util.Collections.unmodifiableSet(skipped));
    }

    private static List<UUID> sorted(Set<UUID> ids) {
        return ids.stream().sorted().toList();
    }

    private record ResolvedNavigatorState(Set<UUID> answered, Set<UUID> skipped) {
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
        log.info("Recovery approved sessionId={} examId={} adminId={}", sessionId, session.getExamId(),
                adminId);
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
        sessionStateStore.deleteQuestionIds(examId);
    }

    private void triggerAutoSubmit(ExamSession session, UUID examId, SubmitReason reason) {
        List<UUID> allIds = questionIds(examId);
        Set<UUID> alreadyAnswered = new HashSet<>(answerRepository.findAnsweredQuestionIds(session.getId()));
        List<UUID> unansweredIds = allIds.stream().filter(id -> !alreadyAnswered.contains(id)).toList();
        session.autoSubmit(unansweredIds, reason, clock.nowEpochMs());
        sessionRepository.save(session);
        answerRepository.saveAll(session.drainPendingAnswers());
        for (UUID questionId : unansweredIds) {
            sessionStateStore.addSkipped(session.getCandidateId(), examId, questionId);
        }
        sessionStateStore.delete(session.getCandidateId(), session.getExamId());
    }

    /** Authored-order question ids, cached in Redis as a shared list so transitions hit one LINDEX read. */
    private List<UUID> questionIds(UUID examId) {
        List<UUID> cached = sessionStateStore.findQuestionIds(examId);
        if (!cached.isEmpty()) {
            return cached;
        }
        List<UUID> ids = questionPort.getAllActiveIds(examId);
        sessionStateStore.saveQuestionIds(examId, ids, QUESTION_IDS_TTL_SECS);
        return ids;
    }

    /** Loads the question at a candidate position, resolving the id through the cached list (OPT-001). */
    private SessionQuestion loadQuestion(UUID examId, int idx, @Nullable Long seed, boolean shuffleOptions) {
        List<UUID> ordered = questionPort.shuffleIds(questionIds(examId), seed);
        if (idx < 0 || idx >= ordered.size()) {
            throw new ResourceNotFoundException("Question at index", idx);
        }
        return questionPort.getById(examId, ordered.get(idx), idx, ordered.size(), seed, shuffleOptions);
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
