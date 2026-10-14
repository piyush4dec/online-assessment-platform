package com.chalknboard.session.application;

import com.chalknboard.session.application.internal.SessionApplicationService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.auth.domain.ports.JwtPort;
import com.chalknboard.session.domain.AnswerRepository;
import com.chalknboard.session.domain.CandidateAnswer;
import com.chalknboard.session.domain.CandidateContact;
import com.chalknboard.session.domain.CandidatePort;
import com.chalknboard.session.domain.ExamRunState;
import com.chalknboard.session.domain.ExamSession;
import com.chalknboard.session.domain.ExamStatePort;
import com.chalknboard.session.domain.QuestionPort;
import com.chalknboard.session.domain.RecoveryRequest;
import com.chalknboard.session.domain.RecoveryRequestRepository;
import com.chalknboard.session.domain.SessionExamConfig;
import com.chalknboard.session.domain.SessionQuestion;
import com.chalknboard.session.domain.SessionRedisState;
import com.chalknboard.session.domain.SessionRepository;
import com.chalknboard.session.domain.SessionStateStore;
import com.chalknboard.session.domain.SessionStatus;
import com.chalknboard.session.domain.SubmitReason;
import com.chalknboard.session.domain.VerifiedCandidate;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.QuestionType;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.UserRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");
    private static final long NOW_MS = NOW.toEpochMilli();
    private static final long UMBRELLA_MS = 600_000L;

    private final UUID institution = UUID.randomUUID();
    private final UUID exam = UUID.randomUUID();
    private final UUID candidate = UUID.randomUUID();
    private final UUID q1 = UUID.randomUUID();
    private final UUID q2 = UUID.randomUUID();
    private final UUID q3 = UUID.randomUUID();

    private final InMemorySessions sessions = new InMemorySessions();
    private final InMemoryAnswers answers = new InMemoryAnswers();
    private final InMemoryRecoveryRequests recoveries = new InMemoryRecoveryRequests();
    private final InMemoryStateStore stateStore = new InMemoryStateStore();
    private final FakeExamState examState = new FakeExamState();
    private final FakeCandidates candidates = new FakeCandidates();
    private final FakeQuestions questions = new FakeQuestions();
    private final RecordingJobs jobs = new RecordingJobs();
    private SessionApplicationService service;

    @BeforeEach
    void setUp() {
        candidates.candidate = new VerifiedCandidate(candidate, institution, exam);
        candidates.contact = new CandidateContact(candidate, "asha@example.com", "Asha Rao");
        examState.config = new SessionExamConfig(600, 60, false, false, 3, 900, 60, com.chalknboard.shared.domain.TimerMode.QUESTION);
        questions.ids = List.of(q1, q2, q3);
        service = new SessionApplicationService(sessions, answers, recoveries, stateStore, examState,
                candidates, questions, new FakeJwt(), jobs,
                new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)),
                new QuestionQueryStub());
    }

    // ── VERIFY / START ───────────────────────────────────────────

    @Test
    void verifyReturnsTheCandidateAndExam() {
        VerifySessionResponse response = service.verify(new VerifySessionCommand("tok", "a@b.com", exam));

        assertThat(response.candidateId()).isEqualTo(candidate);
        assertThat(response.examId()).isEqualTo(exam);
    }

    @Test
    void startBeginsASessionMirrorsItToRedisAndLogsIt() {
        StartSessionResponse response = service.start(command());

        assertThat(response.sessionId()).isNotNull();
        assertThat(response.token()).isEqualTo("cand-" + response.sessionId());
        assertThat(response.question().id()).isEqualTo(q1);
        assertThat(response.umbrellaRemainingMs()).isEqualTo(UMBRELLA_MS);
        assertThat(response.defaultQuestionSecs()).isEqualTo(60);

        ExamSession stored = sessions.byId.get(response.sessionId());
        assertThat(stored.getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
        assertThat(stored.getInstitutionId()).isEqualTo(institution);
        assertThat(stateStore.find(candidate, exam)).isPresent();
        assertThat(jobs.types).containsExactly(JobQueue.JobType.LOG_ACTIVITY_EVENT);
        assertThat(jobs.payloads.get(0)).containsEntry("eventType", "EXAM_STARTED")
                .containsEntry("actorType", "CANDIDATE")
                .containsEntry("examId", exam.toString());
    }

    @Test
    void startDropsAStaleRedisSessionBeforeCreatingANewOne() {
        stateStore.save(candidate, exam, new SessionRedisState(UUID.randomUUID(), candidate, exam,
                SessionStatus.IN_PROGRESS, 5, 1, 1), 100);

        StartSessionResponse response = service.start(command());

        SessionRedisState state = stateStore.find(candidate, exam).orElseThrow();
        assertThat(state.sessionId()).isEqualTo(response.sessionId());
        assertThat(state.currentQuestionIdx()).isZero();
    }

    @Test
    void startRequiresALiveExam() {
        examState.live = false;

        assertCode(() -> service.start(command()), "EXAM_NOT_LIVE");
    }

    @Test
    void repeatStartIsRejectedInsteadOfViolatingTheUniquenessBackstop() {
        service.start(command());

        assertCode(() -> service.start(command()), "SESSION_ALREADY_STARTED");
    }

    @Test
    void startCachesTheQuestionIdsAndSubsequentReadsReuseThem() {
        UUID sessionId = service.start(command()).sessionId();

        assertThat(stateStore.findQuestionIds(exam)).containsExactly(q1, q2, q3);

        service.status(sessionId, principal(sessionId));

        assertThat(questions.getAllActiveIdsCalls).isEqualTo(1);
    }

    @Test
    void autoSubmitAllClearsTheCachedQuestionIds() {
        service.start(command());

        service.autoSubmitAll(exam);

        assertThat(stateStore.findQuestionIds(exam)).isEmpty();
    }

    // ── SUBMIT ───────────────────────────────────────────────────

    @Test
    void submitPersistsTheAnswerUpdatesRedisAndReturnsTheNextQuestion() {
        UUID sessionId = startSession();

        SubmitAnswerResponse response = service.submit(sessionId,
                new SubmitAnswerCommand(q1, List.of("A"), 1_500), principal(sessionId));

        assertThat(response.submitted()).isFalse();
        assertThat(response.question().id()).isEqualTo(q2);
        assertThat(answers.saved).hasSize(1);
        assertThat(answers.saved.get(0).getQuestionId()).isEqualTo(q1);
        assertThat(stateStore.find(candidate, exam).orElseThrow().currentQuestionIdx()).isEqualTo(1);
    }

    @Test
    void submitOnTheFinalQuestionAutoSubmitsTheExam() {
        UUID sessionId = startSession();

        service.submit(sessionId, new SubmitAnswerCommand(q1, List.of("A"), 1_500), principal(sessionId));
        service.submit(sessionId, new SubmitAnswerCommand(q2, List.of("B"), 1_500), principal(sessionId));
        SubmitAnswerResponse response = service.submit(sessionId,
                new SubmitAnswerCommand(q3, List.of("C"), 1_500), principal(sessionId));

        assertThat(response.submitted()).isTrue();
        assertThat(response.question()).isNull();
        ExamSession stored = sessions.byId.get(sessionId);
        assertThat(stored.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(stored.getSubmitReason()).isEqualTo(SubmitReason.CANDIDATE);
        assertThat(answers.saved).hasSize(3);
        assertThat(stateStore.find(candidate, exam)).isEmpty();
    }

    @Test
    void submitIsRejectedWhileTheExamIsPaused() {
        UUID sessionId = startSession();
        examState.state = ExamRunState.PAUSED;

        assertCode(() -> service.submit(sessionId, new SubmitAnswerCommand(q1, List.of("A"), 1), principal(sessionId)),
                "EXAM_PAUSED");
    }

    @Test
    void submitRequiresAnExistingRedisSession() {
        UUID sessionId = startSession();
        stateStore.clear();

        assertCode(() -> service.submit(sessionId, new SubmitAnswerCommand(q1, List.of("A"), 1), principal(sessionId)),
                "SESSION_NOT_FOUND");
    }

    @Test
    void submitIsRejectedOnceTheUmbrellaExpired() {
        ExamSession expired = ExamSession.begin(institution, exam, candidate, UMBRELLA_MS, false,
                "1.1.1.1", "ua", NOW_MS - UMBRELLA_MS - 1);
        sessions.save(expired);
        stateStore.save(candidate, exam, expired.toRedisState(), 100);

        assertCode(() -> service.submit(expired.getId(), new SubmitAnswerCommand(q1, List.of("A"), 1),
                principal(expired.getId())), "UMBRELLA_TIMER_EXPIRED");
    }

    @Test
    void submitRejectsAnUnknownSessionId() {
        startSession();
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.submit(unknown, new SubmitAnswerCommand(q1, List.of("A"), 1),
                principal(unknown))).isInstanceOf(ResourceNotFoundException.class);
    }

    // ── RECONNECT ────────────────────────────────────────────────

    @Test
    void reconnectDeductsTheDisconnectedGapAndReturnsACurrentQuestion() {
        ExamSession session = ExamSession.begin(institution, exam, candidate, UMBRELLA_MS, false,
                "1.1.1.1", "ua", NOW_MS - 100_000);
        session.disconnect(NOW_MS - 50_000);
        sessions.save(session);
        stateStore.save(candidate, exam, session.toRedisState(), 900);

        StartSessionResponse response = service.reconnect(session.getId(), principal(session.getId()));

        assertThat(response.umbrellaRemainingMs()).isEqualTo(500_000);
        assertThat(response.question().id()).isEqualTo(q1);
        assertThat(sessions.byId.get(session.getId()).getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
    }

    @Test
    void reconnectFailsOnceTheGraceWindowHasPassed() {
        ExamSession session = ExamSession.begin(institution, exam, candidate, UMBRELLA_MS, false,
                "1.1.1.1", "ua", NOW_MS - 100_000);
        session.disconnect(NOW_MS - 50_000);
        sessions.save(session);

        assertCode(() -> service.reconnect(session.getId(), principal(session.getId())), "GRACE_WINDOW_EXPIRED");
    }

    // ── AUTO-SUBMIT (candidate) ──────────────────────────────────

    @Test
    void autoSubmitCompletesTheSessionAndClearsRedis() {
        UUID sessionId = startSession();

        service.autoSubmit(sessionId, principal(sessionId));

        assertThat(sessions.byId.get(sessionId).getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(answers.saved).hasSize(3);
        assertThat(stateStore.find(candidate, exam)).isEmpty();
    }

    // ── APPROVE RECOVERY ─────────────────────────────────────────

    @Test
    void approveMintsATokenSavesTheRequestAndEnqueuesTheEmail() {
        ExamSession session = lockedSession();
        UUID admin = UUID.randomUUID();

        service.approve(session.getId(), admin);

        assertThat(sessions.byId.get(session.getId()).getRecoveryAttemptsUsed()).isEqualTo(1);
        assertThat(recoveries.byToken).hasSize(1);
        RecoveryRequest request = recoveries.byToken.values().iterator().next();
        assertThat(request.getApprovedBy()).isEqualTo(admin);
        assertThat(request.getRecoveryToken()).isNotBlank();
        assertThat(jobs.types).containsExactly(JobQueue.JobType.SEND_RECOVERY_EMAIL);
        assertThat(jobs.payloads.get(0)).containsEntry("rawToken", request.getRecoveryToken())
                .containsEntry("sessionId", session.getId().toString())
                .containsEntry("email", "asha@example.com")
                .containsEntry("candidateName", "Asha Rao");
    }

    @Test
    void approveIsRejectedForANonLockedSession() {
        UUID sessionId = startSession();

        assertCode(() -> service.approve(sessionId, UUID.randomUUID()), "SESSION_NOT_LOCKED");
    }

    // ── RESULT SOURCE ────────────────────────────────────────────

    @Test
    void completedSessionsReturnsOnlyCompletedAttempts() {
        ExamSession done = ExamSession.begin(institution, exam, candidate, UMBRELLA_MS, false, null, null, NOW_MS);
        done.autoSubmit(List.of(q1), SubmitReason.TIMER_EXPIRED, NOW_MS + 5_000);
        sessions.save(done);
        sessions.save(ExamSession.begin(institution, exam, UUID.randomUUID(), UMBRELLA_MS, false, null, null, NOW_MS));

        List<SessionResultView> completed = service.completedSessions(exam);

        assertThat(completed).hasSize(1);
        SessionResultView view = completed.get(0);
        assertThat(view.sessionId()).isEqualTo(done.getId());
        assertThat(view.candidateId()).isEqualTo(candidate);
        assertThat(view.institutionId()).isEqualTo(institution);
        assertThat(view.completedAt()).isEqualTo(Instant.ofEpochMilli(NOW_MS + 5_000));
    }

    @Test
    void answersMapsStoredAnswers() {
        UUID session = UUID.randomUUID();
        answers.saved.add(CandidateAnswer.reconstitute(UUID.randomUUID(), session, q1, List.of("A"), false, NOW, 1000));
        answers.saved.add(CandidateAnswer.reconstitute(UUID.randomUUID(), session, q2, List.of(), true, NOW, null));

        List<AnswerView> views = service.answers(session);

        assertThat(views).hasSize(2);
        assertThat(views.get(0).questionId()).isEqualTo(q1);
        assertThat(views.get(0).selectedOptions()).containsExactly("A");
        assertThat(views.get(1).questionId()).isEqualTo(q2);
        assertThat(views.get(1).unanswered()).isTrue();
    }

    @Test
    void startedSessionCountCountsEveryPersistedSession() {
        sessions.save(ExamSession.begin(institution, exam, candidate, UMBRELLA_MS, false, null, null, NOW_MS));
        sessions.save(ExamSession.begin(institution, exam, UUID.randomUUID(), UMBRELLA_MS, false, null, null, NOW_MS));

        assertThat(service.startedSessionCount(exam)).isEqualTo(2);
    }

    // ── EXAM LIFECYCLE ───────────────────────────────────────────

    @Test
    void shiftTimersPushesEveryActiveSessionForward() {
        ExamSession first = ExamSession.begin(institution, exam, candidate, UMBRELLA_MS, false, null, null, NOW_MS);
        UUID other = UUID.randomUUID();
        ExamSession second = ExamSession.begin(institution, exam, other, UMBRELLA_MS, false, null, null, NOW_MS);
        sessions.save(first);
        sessions.save(second);
        stateStore.save(candidate, exam, first.toRedisState(), 900);

        service.shiftTimers(exam, 5_000);

        assertThat(first.getTimer().startedAtMs()).isEqualTo(NOW_MS + 5_000);
        assertThat(second.getTimer().startedAtMs()).isEqualTo(NOW_MS + 5_000);
        assertThat(stateStore.find(candidate, exam).orElseThrow().startedAtMs()).isEqualTo(NOW_MS + 5_000);
    }

    @Test
    void autoSubmitAllForceClosesEveryActiveSession() {
        UUID sessionId = startSession();
        UUID other = UUID.randomUUID();
        sessions.save(ExamSession.begin(institution, exam, other, UMBRELLA_MS, false, null, null, NOW_MS));

        service.autoSubmitAll(exam);

        assertThat(sessions.byId.get(sessionId).getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(sessions.byId.get(sessionId).getSubmitReason()).isEqualTo(SubmitReason.FORCE_CLOSE);
        assertThat(stateStore.find(candidate, exam)).isEmpty();
    }

    // ── STATUS ───────────────────────────────────────────────────

    @Test
    void statusReportsRemainingTimeAndTheCurrentQuestion() {
        UUID sessionId = startSession();

        SessionStatusResponse response = service.status(sessionId, principal(sessionId));

        assertThat(response.status()).isEqualTo("IN_PROGRESS");
        assertThat(response.remainingMs()).isEqualTo(UMBRELLA_MS);
        assertThat(response.currentQuestionIdx()).isZero();
        assertThat(response.question().id()).isEqualTo(q1);
        assertThat(response.answeredQuestionIds()).isEmpty();
        assertThat(response.skippedQuestionIds()).isEmpty();
    }

    @Test
    void statusDistinguishesAnsweredFromSkippedQuestions() {
        UUID sessionId = startSession();

        service.submit(sessionId, new SubmitAnswerCommand(q1, List.of("A"), 1_500), principal(sessionId));
        service.submit(sessionId, new SubmitAnswerCommand(q2, List.of(), 1_500), principal(sessionId));

        SessionStatusResponse response = service.status(sessionId, principal(sessionId));

        assertThat(response.answeredQuestionIds()).containsExactly(q1);
        assertThat(response.skippedQuestionIds()).containsExactly(q2);
    }

    @Test
    void statusReseedsNavigatorStateFromTheDatabaseOnACacheMiss() {
        UUID sessionId = startSession();
        service.submit(sessionId, new SubmitAnswerCommand(q1, List.of("A"), 1_500), principal(sessionId));
        service.submit(sessionId, new SubmitAnswerCommand(q2, List.of(), 1_500), principal(sessionId));
        stateStore.answered.clear();
        stateStore.skipped.clear();
        sessions.byId.get(sessionId); // ensure aggregate is authoritative

        SessionStatusResponse response = service.status(sessionId, principal(sessionId));

        assertThat(response.answeredQuestionIds()).containsExactly(q1);
        assertThat(response.skippedQuestionIds()).containsExactly(q2);
        assertThat(stateStore.answeredIds(candidate, exam)).containsExactly(q1);
        assertThat(stateStore.skippedIds(candidate, exam)).containsExactly(q2);
    }

    // ── helpers ──────────────────────────────────────────────────

    private StartExamCommand command() {
        return new StartExamCommand("tok-123", "a@b.com", exam, "1.2.3.4", "ua");
    }

    private UUID startSession() {
        return service.start(command()).sessionId();
    }

    private AuthPrincipal principal(UUID sessionId) {
        return new AuthPrincipal(candidate, UserRole.CANDIDATE, institution, "jti", exam, sessionId);
    }

    private ExamSession lockedSession() {
        ExamSession session = ExamSession.begin(institution, exam, candidate, UMBRELLA_MS, false,
                null, null, NOW_MS);
        session.disconnect(NOW_MS);
        session.lock(NOW_MS);
        return sessions.save(session);
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
    }

    static class InMemorySessions implements SessionRepository {

        final Map<UUID, ExamSession> byId = new LinkedHashMap<>();

        @Override
        public ExamSession save(ExamSession session) {
            byId.put(session.getId(), session);
            return session;
        }

        @Override
        public Optional<ExamSession> findById(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<ExamSession> findByCandidateAndExam(UUID candidateId, UUID examId) {
            return byId.values().stream()
                    .filter(s -> s.getCandidateId().equals(candidateId) && s.getExamId().equals(examId))
                    .findFirst();
        }

        @Override
        public List<ExamSession> findByExamId(UUID examId) {
            return byId.values().stream()
                    .filter(s -> s.getExamId().equals(examId))
                    .toList();
        }

        @Override
        public List<ExamSession> findActiveByExamId(UUID examId) {
            return byId.values().stream()
                    .filter(s -> s.getExamId().equals(examId))
                    .filter(s -> s.getStatus() == SessionStatus.IN_PROGRESS
                            || s.getStatus() == SessionStatus.DISCONNECTED)
                    .toList();
        }

        @Override
        public List<ExamSession> findByExamIdAndStatus(UUID examId, SessionStatus status) {
            return byId.values().stream()
                    .filter(s -> s.getExamId().equals(examId) && s.getStatus() == status)
                    .toList();
        }
    }

    static class InMemoryAnswers implements AnswerRepository {

        final List<CandidateAnswer> saved = new ArrayList<>();

        @Override
        public void saveAll(List<CandidateAnswer> answers) {
            saved.addAll(answers);
        }

        @Override
        public List<UUID> findAnsweredQuestionIds(UUID sessionId) {
            return saved.stream().filter(a -> a.getSessionId().equals(sessionId))
                    .map(CandidateAnswer::getQuestionId).distinct().toList();
        }

        @Override
        public List<CandidateAnswer> findBySessionId(UUID sessionId) {
            return saved.stream().filter(a -> a.getSessionId().equals(sessionId)).toList();
        }
    }

    static class InMemoryRecoveryRequests implements RecoveryRequestRepository {

        final Map<UUID, RecoveryRequest> byToken = new LinkedHashMap<>();

        @Override
        public RecoveryRequest save(RecoveryRequest request) {
            byToken.put(request.getId(), request);
            return request;
        }

        @Override
        public Optional<RecoveryRequest> findByToken(String recoveryToken) {
            return byToken.values().stream()
                    .filter(r -> recoveryToken.equals(r.getRecoveryToken()))
                    .findFirst();
        }

        @Override
        public List<RecoveryRequest> findPendingByExamId(UUID examId) {
            return byToken.values().stream().filter(r -> !r.isApproved()).toList();
        }
    }

static class InMemoryStateStore implements SessionStateStore {

        final Map<String, SessionRedisState> store = new HashMap<>();
        final Map<UUID, List<UUID>> questionIds = new HashMap<>();
        final Map<String, Set<UUID>> answered = new HashMap<>();
        final Map<String, Set<UUID>> skipped = new HashMap<>();

        private String key(UUID candidateId, UUID examId) {
            return candidateId + ":" + examId;
        }

        @Override
        public void save(UUID candidateId, UUID examId, SessionRedisState state, long ttlSecs) {
            store.put(key(candidateId, examId), state);
        }

        @Override
        public Optional<SessionRedisState> find(UUID candidateId, UUID examId) {
            return Optional.ofNullable(store.get(key(candidateId, examId)));
        }

        @Override
        public void updateIndex(UUID candidateId, UUID examId, int index) {
            find(candidateId, examId).ifPresent(s -> store.put(key(candidateId, examId), s.withIndex(index)));
        }

        @Override
        public void updateTimer(UUID candidateId, UUID examId, long remainingMs) {
            find(candidateId, examId).ifPresent(s -> store.put(key(candidateId, examId), s.withRemaining(remainingMs)));
        }

        @Override
        public void shiftStartedAt(UUID candidateId, UUID examId, long elapsedMs) {
            find(candidateId, examId).ifPresent(s -> store.put(key(candidateId, examId), s.shiftStartedAt(elapsedMs)));
        }

        @Override
        public void setTtl(UUID candidateId, UUID examId, long seconds) {
            // TTL is not modelled in the in-memory fake.
        }

        @Override
        public void delete(UUID candidateId, UUID examId) {
            store.remove(key(candidateId, examId));
            answered.remove(key(candidateId, examId));
            skipped.remove(key(candidateId, examId));
        }

        @Override
        public boolean exists(UUID candidateId, UUID examId) {
            return store.containsKey(key(candidateId, examId));
        }

        @Override
        public void addAnswered(UUID candidateId, UUID examId, UUID questionId) {
            answered.computeIfAbsent(key(candidateId, examId), k -> new HashSet<>()).add(questionId);
        }

        @Override
        public void addSkipped(UUID candidateId, UUID examId, UUID questionId) {
            skipped.computeIfAbsent(key(candidateId, examId), k -> new HashSet<>()).add(questionId);
        }

        @Override
        public Set<UUID> answeredIds(UUID candidateId, UUID examId) {
            Set<UUID> set = answered.get(key(candidateId, examId));
            return set == null ? Set.of() : java.util.Collections.unmodifiableSet(set);
        }

        @Override
        public Set<UUID> skippedIds(UUID candidateId, UUID examId) {
            Set<UUID> set = skipped.get(key(candidateId, examId));
            return set == null ? Set.of() : java.util.Collections.unmodifiableSet(set);
        }

        @Override
        public void saveQuestionIds(UUID examId, List<UUID> ids, long ttlSecs) {
            questionIds.put(examId, List.copyOf(ids));
        }

        @Override
        public List<UUID> findQuestionIds(UUID examId) {
            return questionIds.getOrDefault(examId, List.of());
        }

        @Override
        public void deleteQuestionIds(UUID examId) {
            questionIds.remove(examId);
        }

        void clear() {
            store.clear();
        }
    }

    static class FakeExamState implements ExamStatePort {

        ExamRunState state = ExamRunState.LIVE;
        SessionExamConfig config;
        boolean live = true;

        @Override
        public ExamRunState getCurrentState(UUID examId) {
            return state;
        }

        @Override
        public SessionExamConfig getConfig(UUID examId) {
            return config;
        }

        @Override
        public void requireLive(UUID examId) {
            if (!live) {
                throw new BusinessRuleException("EXAM_NOT_LIVE");
            }
        }

        @Override
        public Optional<Long> getPausedAt(UUID examId) {
            return Optional.empty();
        }
    }

    static class FakeCandidates implements CandidatePort {

        VerifiedCandidate candidate;
        CandidateContact contact;

        @Override
        public VerifiedCandidate verifyAndGet(String inviteToken, String email, UUID examId) {
            if (candidate == null) {
                throw new BusinessRuleException("INVALID_INVITE_TOKEN");
            }
            return candidate;
        }

        @Override
        public Optional<CandidateContact> contactOf(UUID candidateId) {
            return Optional.ofNullable(contact);
        }
    }

    static class FakeQuestions implements QuestionPort {

        List<UUID> ids = List.of();
        int getAllActiveIdsCalls = 0;

        @Override
        public SessionQuestion getForCandidate(UUID examId, int idx, Long seed, boolean shuffle) {
            int clamped = Math.min(Math.max(idx, 0), ids.size() - 1);
            UUID id = ids.get(clamped);
            return new SessionQuestion(id, idx, ids.size(), "Question " + idx,
                    QuestionType.MCQ_SINGLE, 60, List.of(new SessionQuestion.Option("A", "Option A")));
        }

        @Override
        public SessionQuestion getById(UUID examId, UUID questionId, int idx, int total, Long seed, boolean shuffle) {
            return new SessionQuestion(questionId, idx, total, "Question " + idx,
                    QuestionType.MCQ_SINGLE, 60, List.of(new SessionQuestion.Option("A", "Option A")));
        }

        @Override
        public List<UUID> shuffleIds(List<UUID> ids, Long seed) {
            return ids;
        }

        @Override
        public List<UUID> getAllActiveIds(UUID examId) {
            getAllActiveIdsCalls++;
            return ids;
        }

        @Override
        public int countActive(UUID examId) {
            return ids.size();
        }
    }

    static class FakeJwt implements JwtPort {

        @Override
        public String issueAdminToken(UUID userId, UUID institutionId, UserRole role) {
            return "admin";
        }

        @Override
        public String generateCandidateToken(UUID candidateId, UUID examId, UUID sessionId, UUID institutionId) {
            return "cand-" + sessionId;
        }

        @Override
        public com.chalknboard.shared.domain.VerifiedToken verify(String token) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void revoke(String jti, Duration ttl) {
        }

        @Override
        public boolean isRevoked(String jti) {
            return false;
        }
    }

    static class RecordingJobs implements JobQueue {

        final List<JobType> types = new ArrayList<>();
        final List<Map<String, String>> payloads = new ArrayList<>();

        @Override
        public void enqueue(JobType type, Map<String, String> payload) {
            types.add(type);
            payloads.add(Map.copyOf(payload));
        }
    }

    static class QuestionQueryStub implements com.chalknboard.question.application.QuestionQueryUseCase {
        @Override
        public com.chalknboard.question.application.QuestionForCandidate getForCandidate(java.util.UUID examId, int index, Long seed, boolean shuffleOptions) {
            throw new UnsupportedOperationException();
        }

        @Override
        public com.chalknboard.question.application.QuestionForCandidate getById(java.util.UUID examId, java.util.UUID questionId, int index, int total, Long seed, boolean shuffleOptions) {
            throw new UnsupportedOperationException();
        }

        @Override
        public java.util.List<java.util.UUID> shuffleIds(java.util.List<java.util.UUID> authoredOrderIds, Long seed) {
            return authoredOrderIds;
        }

        @Override
        public java.util.List<java.util.UUID> getAllActiveIds(java.util.UUID examId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public java.util.List<com.chalknboard.question.application.AnswerKeyView> answerKeys(java.util.UUID examId) {
            return java.util.List.of();
        }

        @Override
        public int countActive(java.util.UUID examId) {
            return 0;
        }
    }
}
