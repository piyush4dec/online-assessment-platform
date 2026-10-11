package com.chalknboard.session.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamSessionTest {

    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();
    private static final UUID CANDIDATE = UUID.randomUUID();
    private static final long START = 1_000L;
    private static final long UMBRELLA = 600_000L;

    @Test
    void beginStartsAnInProgressSessionWithNoSeedUnlessRandomised() {
        ExamSession session = begin(false);

        assertThat(session.getId()).isNotNull();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
        assertThat(session.getCurrentQuestionIdx()).isZero();
        assertThat(session.getQuestionSeed()).isNull();
        assertThat(session.getRecoveryAttemptsUsed()).isZero();
        assertThat(session.getTimer().umbrellaRemainingMs()).isEqualTo(UMBRELLA);
        assertThat(session.getStartedAt()).isEqualTo(Instant.ofEpochMilli(START));
        assertThat(session.getIpAddress()).isEqualTo("10.0.0.1");
        assertThat(session.getUserAgent()).isEqualTo("JUnit");
    }

    @Test
    void beginDrawsASeedWhenQuestionsAreRandomised() {
        assertThat(begin(true).getQuestionSeed()).isNotNull();
    }

    @Test
    void submitAnswerAdvancesTheIndexAndBuffersTheAnswer() {
        ExamSession session = begin(false);

        AnswerRecord record = session.submitAnswer(UUID.randomUUID(), List.of("A"), 4_000, 11_000, false);

        assertThat(record.nextQuestionIdx()).isEqualTo(1);
        assertThat(record.remainingMs()).isEqualTo(UMBRELLA - (11_000 - START));
        assertThat(record.answer().isUnanswered()).isFalse();
        assertThat(record.answer().getSelectedOptions()).containsExactly("A");
        assertThat(session.getCurrentQuestionIdx()).isEqualTo(1);
        assertThat(session.getUpdatedAt()).isEqualTo(Instant.ofEpochMilli(11_000));
        assertThat(session.drainPendingAnswers()).hasSize(1);
        assertThat(session.drainPendingAnswers()).isEmpty();
    }

    @Test
    void submitAnswerSnapshotsRemainingSoLaterCallsStartFromThere() {
        ExamSession session = begin(false);
        session.submitAnswer(UUID.randomUUID(), List.of("A"), 1_000, 11_000, false);

        AnswerRecord second = session.submitAnswer(UUID.randomUUID(), List.of("B"), 1_000, 21_000, false);

        assertThat(second.remainingMs()).isEqualTo(UMBRELLA - (21_000 - START));
    }

    @Test
    void submitAnswerIsRejectedWhileTheExamIsPaused() {
        ExamSession session = begin(false);

        assertCode(() -> session.submitAnswer(UUID.randomUUID(), List.of("A"), 1, 11_000, true), "EXAM_PAUSED");
    }

    @Test
    void submitAnswerIsRejectedOnceTheUmbrellaExpires() {
        ExamSession session = begin(false);

        assertCode(() -> session.submitAnswer(UUID.randomUUID(), List.of("A"), 1, START + UMBRELLA + 1, false),
                "UMBRELLA_TIMER_EXPIRED");
    }

    @Test
    void submitAnswerRequiresAnActiveSession() {
        ExamSession session = begin(false);
        session.disconnect(11_000);

        assertCode(() -> session.submitAnswer(UUID.randomUUID(), List.of("A"), 1, 12_000, false),
                "SESSION_NOT_ACTIVE");
    }

    @Test
    void autoSubmitCompletesAndMarksMissingQuestionsUnanswered() {
        ExamSession session = begin(false);
        UUID q1 = UUID.randomUUID();
        UUID q2 = UUID.randomUUID();
        UUID q3 = UUID.randomUUID();
        session.submitAnswer(q1, List.of("A"), 1_000, 11_000, false);

        session.autoSubmit(List.of(q1, q2, q3), SubmitReason.TIMER_EXPIRED, 20_000);

        assertThat(session.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(session.getCompletedAt()).isEqualTo(Instant.ofEpochMilli(20_000));
        assertThat(session.getSubmitReason()).isEqualTo(SubmitReason.TIMER_EXPIRED);
        List<CandidateAnswer> answers = session.drainPendingAnswers();
        assertThat(answers).hasSize(3);
        assertThat(answers).filteredOn(CandidateAnswer::isUnanswered)
                .extracting(CandidateAnswer::getQuestionId)
                .containsExactlyInAnyOrder(q2, q3);
    }

    @Test
    void autoSubmitIsIdempotentOnceCompleted() {
        ExamSession session = begin(false);
        session.autoSubmit(List.of(UUID.randomUUID()), SubmitReason.CANDIDATE, 20_000);
        session.drainPendingAnswers();

        session.autoSubmit(List.of(UUID.randomUUID()), SubmitReason.FORCE_CLOSE, 30_000);

        assertThat(session.getSubmitReason()).isEqualTo(SubmitReason.CANDIDATE);
        assertThat(session.drainPendingAnswers()).isEmpty();
    }

    @Test
    void disconnectFreezesRemainingTimeAndSetsTheStatus() {
        ExamSession session = begin(false);

        session.disconnect(11_000);

        assertThat(session.getStatus()).isEqualTo(SessionStatus.DISCONNECTED);
        assertThat(session.getDisconnectedAt()).isEqualTo(Instant.ofEpochMilli(11_000));
        assertThat(session.getTimer().umbrellaRemainingMs()).isEqualTo(UMBRELLA - (11_000 - START));
        assertThat(session.getTimer().startedAtMs()).isEqualTo(11_000);
    }

    @Test
    void reconnectRestoresInProgressAndDeductsTheDisconnectGap() {
        ExamSession session = begin(false);
        session.disconnect(11_000);

        long remaining = session.reconnect(21_000);

        assertThat(remaining).isEqualTo(UMBRELLA - (21_000 - START));
        assertThat(session.getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
        assertThat(session.getDisconnectedAt()).isNull();
    }

    @Test
    void reconnectIsRejectedWhenNotDisconnected() {
        ExamSession session = begin(false);

        assertCode(() -> session.reconnect(11_000), "SESSION_NOT_DISCONNECTED");
    }

    @Test
    void reconnectIsRejectedOnceTheUmbrellaHasExpired() {
        ExamSession session = begin(false);
        session.disconnect(11_000);

        assertCode(() -> session.reconnect(START + UMBRELLA + 1), "UMBRELLA_TIMER_EXPIRED");
    }

    @Test
    void lockRequiresADisconnectedSession() {
        ExamSession session = begin(false);

        assertCode(() -> session.lock(11_000), "SESSION_NOT_DISCONNECTED");
        session.disconnect(11_000);
        session.lock(12_000);

        assertThat(session.getStatus()).isEqualTo(SessionStatus.LOCKED);
    }

    @Test
    void approveRecoveryOnlyWorksOnALockedSessionAndRespectsTheAttemptLimit() {
        ExamSession session = begin(false);
        session.disconnect(11_000);

        assertCode(() -> session.approveRecovery(UUID.randomUUID(), 3, 12_000), "SESSION_NOT_LOCKED");

        session.lock(12_000);
        session.approveRecovery(UUID.randomUUID(), 1, 13_000);
        assertThat(session.getRecoveryAttemptsUsed()).isEqualTo(1);
        assertCode(() -> session.approveRecovery(UUID.randomUUID(), 1, 14_000), "RECOVERY_ATTEMPTS_EXHAUSTED");
    }

    @Test
    void applyPauseShiftExtendsTheDeadline() {
        ExamSession session = begin(false);
        session.disconnect(11_000);
        session.reconnect(11_500);

        session.applyPauseShift(5_000, 12_000);
        session.submitAnswer(UUID.randomUUID(), List.of("A"), 1, 12_000, false);

        // After the pause the deadline moved 5s later: the original expiry no longer bites.
        assertThat(session.getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
        assertThat(session.getTimer().computeRemaining(START + UMBRELLA + 1)).isEqualTo(4_999);
    }

    @Test
    void redisStateMirrorsTheSession() {
        ExamSession session = begin(false);
        session.submitAnswer(UUID.randomUUID(), List.of("A"), 1, 11_000, false);

        SessionRedisState state = session.toRedisState();

        assertThat(state.sessionId()).isEqualTo(session.getId());
        assertThat(state.candidateId()).isEqualTo(CANDIDATE);
        assertThat(state.examId()).isEqualTo(EXAM);
        assertThat(state.currentQuestionIdx()).isEqualTo(1);
        assertThat(state.status()).isEqualTo(SessionStatus.IN_PROGRESS);
    }

    @Test
    void reconstitutePreservesAllState() {
        SessionTimer timer = new SessionTimer(123_000, 456_000);
        ExamSession session = ExamSession.reconstitute(UUID.randomUUID(), INSTITUTION, EXAM, CANDIDATE,
                SessionStatus.DISCONNECTED, 7L, 3, timer, 2, SubmitReason.FORCE_CLOSE,
                Instant.ofEpochMilli(1), Instant.ofEpochMilli(2), Instant.ofEpochMilli(456_000),
                "1.2.3.4", "ua", Instant.ofEpochMilli(10), Instant.ofEpochMilli(20));

        assertThat(session.getStatus()).isEqualTo(SessionStatus.DISCONNECTED);
        assertThat(session.getQuestionSeed()).isEqualTo(7L);
        assertThat(session.getCurrentQuestionIdx()).isEqualTo(3);
        assertThat(session.getTimer()).isEqualTo(timer);
        assertThat(session.getRecoveryAttemptsUsed()).isEqualTo(2);
        assertThat(session.getSubmitReason()).isEqualTo(SubmitReason.FORCE_CLOSE);
        assertThat(session.getIpAddress()).isEqualTo("1.2.3.4");
        assertThat(session.drainPendingAnswers()).isEmpty();
    }

    private static ExamSession begin(boolean randomize) {
        return ExamSession.begin(INSTITUTION, EXAM, CANDIDATE, UMBRELLA, randomize, "10.0.0.1", "JUnit", START);
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
    }
}
