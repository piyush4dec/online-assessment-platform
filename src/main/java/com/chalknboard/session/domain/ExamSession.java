package com.chalknboard.session.domain;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.jspecify.annotations.Nullable;

/**
 * A candidate's exam attempt — the hot-path aggregate. All timing and lifecycle rules live here, and
 * every mutating operation takes an explicit {@code nowMs} so behaviour is deterministic in tests.
 *
 * <p>Answers produced during a request are buffered in {@link #drainPendingAnswers()} and persisted
 * by the application service; the aggregate itself never talks to a repository.
 */
public class ExamSession {

    private final UUID id;
    private final UUID institutionId;
    private final UUID examId;
    private final UUID candidateId;
    private SessionStatus status;
    @Nullable private Long questionSeed;
    private int currentQuestionIdx;
    private SessionTimer timer;
    private int recoveryAttemptsUsed;
    @Nullable private SubmitReason submitReason;
    private Instant startedAt;
    @Nullable private Instant completedAt;
    @Nullable private Instant disconnectedAt;
    private String ipAddress;
    private String userAgent;
    private Instant createdAt;
    private Instant updatedAt;

    private final List<CandidateAnswer> pendingAnswers = new ArrayList<>();

    @SuppressWarnings("NullAway")
    private ExamSession(UUID id, UUID institutionId, UUID examId, UUID candidateId) {
        this.id = Objects.requireNonNull(id);
        this.institutionId = Objects.requireNonNull(institutionId);
        this.examId = Objects.requireNonNull(examId);
        this.candidateId = Objects.requireNonNull(candidateId);
    }

    /** Starts a fresh attempt. A random question seed is only drawn when the exam randomises questions. */
    public static ExamSession begin(UUID institutionId, UUID examId, UUID candidateId,
                                    long umbrellaDurationMs, boolean randomize, String ip, String userAgent,
                                    long nowMs) {
        ExamSession session = new ExamSession(UUID.randomUUID(), institutionId, examId, candidateId);
        session.status = SessionStatus.IN_PROGRESS;
        session.questionSeed = randomize ? ThreadLocalRandom.current().nextLong() : null;
        session.currentQuestionIdx = 0;
        session.timer = new SessionTimer(umbrellaDurationMs, nowMs);
        session.recoveryAttemptsUsed = 0;
        session.startedAt = Instant.ofEpochMilli(nowMs);
        session.ipAddress = ip;
        session.userAgent = userAgent;
        session.createdAt = session.startedAt;
        session.updatedAt = session.startedAt;
        return session;
    }

    /** Rebuilds the aggregate from persisted state. Intended for infrastructure mappers only. */
    public static ExamSession reconstitute(UUID id, UUID institutionId, UUID examId, UUID candidateId,
                                           SessionStatus status, @Nullable Long questionSeed,
                                           int currentQuestionIdx,
                                           SessionTimer timer, int recoveryAttemptsUsed,
                                           @Nullable SubmitReason submitReason, Instant startedAt,
                                           @Nullable Instant completedAt,
                                           @Nullable Instant disconnectedAt, String ipAddress, String userAgent,
                                           Instant createdAt, Instant updatedAt) {
        ExamSession session = new ExamSession(id, institutionId, examId, candidateId);
        session.status = Objects.requireNonNull(status);
        session.questionSeed = questionSeed;
        session.currentQuestionIdx = currentQuestionIdx;
        session.timer = Objects.requireNonNull(timer);
        session.recoveryAttemptsUsed = recoveryAttemptsUsed;
        session.submitReason = submitReason;
        session.startedAt = startedAt;
        session.completedAt = completedAt;
        session.disconnectedAt = disconnectedAt;
        session.ipAddress = ipAddress;
        session.userAgent = userAgent;
        session.createdAt = createdAt;
        session.updatedAt = updatedAt;
        return session;
    }

    /** Records one answer and returns what the client needs next. */
    public AnswerRecord submitAnswer(UUID questionId, List<String> options, int timeTakenMs,
                                     long nowMs, boolean examIsPaused) {
        assertInProgress("submitAnswer");
        if (examIsPaused) {
            throw new BusinessRuleException("EXAM_PAUSED");
        }
        if (timer.isExpired(nowMs)) {
            throw new BusinessRuleException("UMBRELLA_TIMER_EXPIRED");
        }

        long remaining = timer.computeRemaining(nowMs);
        Instant now = Instant.ofEpochMilli(nowMs);
        pendingAnswers.add(CandidateAnswer.answered(id, questionId, options, timeTakenMs, now));

        // Freeze the remaining time so a later reconnect has an accurate ceiling.
        timer = timer.snapshotAt(nowMs);
        currentQuestionIdx++;
        updatedAt = now;
        return new AnswerRecord(pendingAnswers.get(pendingAnswers.size() - 1), remaining, currentQuestionIdx);
    }

    /**
     * Completes the attempt, marking every question without a buffered answer as unanswered.
     * Persistence relies on the {@code (session_id, question_id)} unique constraint, so re-marking an
     * already-answered question is harmless. Idempotent once completed.
     */
    public void autoSubmit(List<UUID> allQuestionIds, SubmitReason reason, long nowMs) {
        if (status == SessionStatus.COMPLETED) {
            return;
        }
        Set<UUID> answered = new HashSet<>();
        for (CandidateAnswer answer : pendingAnswers) {
            answered.add(answer.getQuestionId());
        }
        Instant now = Instant.ofEpochMilli(nowMs);
        for (UUID questionId : allQuestionIds) {
            if (!answered.contains(questionId)) {
                pendingAnswers.add(CandidateAnswer.unanswered(id, questionId, now));
            }
        }
        status = SessionStatus.COMPLETED;
        completedAt = now;
        submitReason = reason;
        updatedAt = now;
    }

    /** Marks the session disconnected, freezing the remaining time for the grace window. */
    public void disconnect(long nowMs) {
        assertInProgress("disconnect");
        timer = timer.snapshotAt(nowMs);
        status = SessionStatus.DISCONNECTED;
        disconnectedAt = Instant.ofEpochMilli(nowMs);
        updatedAt = disconnectedAt;
    }

    /** Self-service reconnect within the grace window. Returns the recomputed remaining time. */
    public long reconnect(long nowMs) {
        if (status != SessionStatus.DISCONNECTED) {
            throw new BusinessRuleException("SESSION_NOT_DISCONNECTED");
        }
        long elapsedSinceDisconnect = nowMs - Objects.requireNonNull(disconnectedAt, "disconnectedAt is null in reconnect").toEpochMilli();
        long newRemaining = timer.umbrellaRemainingMs() - elapsedSinceDisconnect;
        if (newRemaining <= 0) {
            throw new BusinessRuleException("UMBRELLA_TIMER_EXPIRED");
        }
        timer = new SessionTimer(newRemaining, nowMs);
        status = SessionStatus.IN_PROGRESS;
        disconnectedAt = null;
        updatedAt = Instant.ofEpochMilli(nowMs);
        return newRemaining;
    }

    /** Locks a disconnected session once the grace window has elapsed; only then can recovery be approved. */
    public void lock(long nowMs) {
        if (status != SessionStatus.DISCONNECTED) {
            throw new BusinessRuleException("SESSION_NOT_DISCONNECTED");
        }
        status = SessionStatus.LOCKED;
        updatedAt = Instant.ofEpochMilli(nowMs);
    }

    /** Pushes the deadline forward by the duration of an admin pause. */
    public void applyPauseShift(long pauseElapsedMs, long nowMs) {
        timer = timer.shiftForResume(pauseElapsedMs);
        updatedAt = Instant.ofEpochMilli(nowMs);
    }

    /** Admin approval of a locked session's recovery. Consumes one of the allowed attempts. */
    public void approveRecovery(UUID adminId, int maxAttempts, long nowMs) {
        if (status != SessionStatus.LOCKED) {
            throw new BusinessRuleException("SESSION_NOT_LOCKED");
        }
        if (recoveryAttemptsUsed >= maxAttempts) {
            throw new BusinessRuleException("RECOVERY_ATTEMPTS_EXHAUSTED");
        }
        recoveryAttemptsUsed++;
        updatedAt = Instant.ofEpochMilli(nowMs);
    }

    /** Returns and clears the answers buffered by the caller's operations. */
    public List<CandidateAnswer> drainPendingAnswers() {
        List<CandidateAnswer> copy = List.copyOf(pendingAnswers);
        pendingAnswers.clear();
        return copy;
    }

    public SessionRedisState toRedisState() {
        return SessionRedisState.from(this);
    }

    private void assertInProgress(String op) {
        if (status != SessionStatus.IN_PROGRESS) {
            throw new BusinessRuleException("SESSION_NOT_ACTIVE",
                    "Operation '" + op + "' requires IN_PROGRESS, was " + status);
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public UUID getExamId() {
        return examId;
    }

    public UUID getCandidateId() {
        return candidateId;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public @Nullable Long getQuestionSeed() {
        return questionSeed;
    }

    public int getCurrentQuestionIdx() {
        return currentQuestionIdx;
    }

    public SessionTimer getTimer() {
        return timer;
    }

    public int getRecoveryAttemptsUsed() {
        return recoveryAttemptsUsed;
    }

    public @Nullable SubmitReason getSubmitReason() {
        return submitReason;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public @Nullable Instant getCompletedAt() {
        return completedAt;
    }

    public @Nullable Instant getDisconnectedAt() {
        return disconnectedAt;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
