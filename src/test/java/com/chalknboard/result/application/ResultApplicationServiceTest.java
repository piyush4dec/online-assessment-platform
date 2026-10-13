package com.chalknboard.result.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.ExamSummary;
import com.chalknboard.result.domain.ResultAnswer;
import com.chalknboard.result.domain.ResultExamConfig;
import com.chalknboard.result.domain.ResultExamPort;
import com.chalknboard.result.domain.ResultQuestion;
import com.chalknboard.result.domain.ResultQuestionPort;
import com.chalknboard.result.domain.ResultRepository;
import com.chalknboard.result.domain.ResultSession;
import com.chalknboard.result.domain.ResultSessionPort;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResultApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-11T10:00:00Z");

    private final UUID exam = UUID.randomUUID();
    private final UUID institution = UUID.randomUUID();
    private final UUID candidateA = UUID.randomUUID();
    private final UUID candidateB = UUID.randomUUID();
    private final UUID sessionA = UUID.randomUUID();
    private final UUID sessionB = UUID.randomUUID();

    private final InMemoryResults results = new InMemoryResults();
    private final FakeSessions sessions = new FakeSessions();
    private final FakeQuestions questions = new FakeQuestions();
    private final FakeExams exams = new FakeExams();
    private final ResultApplicationService service = new ResultApplicationService(results, sessions, questions,
            exams, new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)), new MetricsRecorder() { });

    @Test
    void computesScoresRanksAndSummaryForEveryCompletedSession() {
        UUID q1 = questions.singleQuestion();
        UUID q2 = questions.multiQuestion();
        sessions.completed = List.of(
                new ResultSession(sessionA, candidateA, institution, NOW.minusSeconds(600), NOW.minusSeconds(300)),
                new ResultSession(sessionB, candidateB, institution, NOW.minusSeconds(600), NOW.minusSeconds(120)));
        sessions.answers.put(sessionA, List.of(
                new ResultAnswer(q1, List.of("A"), false),
                new ResultAnswer(q2, List.of("A", "B"), false)));
        sessions.answers.put(sessionB, List.of(
                new ResultAnswer(q1, List.of("B"), false),
                new ResultAnswer(q2, List.of(), true)));
        sessions.registered = 5;
        sessions.started = 3;

        service.compute(exam);

        assertThat(results.stored).hasSize(2);
        CandidateResult best = results.stored.stream().filter(r -> r.getSessionId().equals(sessionA)).findFirst().orElseThrow();
        CandidateResult worst = results.stored.stream().filter(r -> r.getSessionId().equals(sessionB)).findFirst().orElseThrow();
        assertThat(best.getScore().total()).isEqualByComparingTo("3");
        assertThat(best.getRank()).isEqualTo(1);
        assertThat(best.getPercentile()).isEqualByComparingTo("50.00");
        assertThat(worst.getScore().total()).isEqualByComparingTo("0");
        assertThat(worst.getRank()).isEqualTo(2);
        assertThat(worst.getPercentile()).isEqualByComparingTo("0.00");

        ExamSummary summary = results.summaryByExam.get(exam);
        assertThat(summary.totalRegistered()).isEqualTo(5);
        assertThat(summary.totalStarted()).isEqualTo(3);
        assertThat(summary.totalCompleted()).isEqualTo(2);
        assertThat(summary.totalNotStarted()).isEqualTo(2);
        assertThat(summary.avgScore()).isEqualByComparingTo("1.50");
        assertThat(summary.highestScore()).isEqualByComparingTo("3");
        assertThat(summary.lowestScore()).isEqualByComparingTo("0");
    }

    @Test
    void aSecondComputeReplacesTheStoredResultRatherThanDuplicatingIt() {
        UUID q1 = questions.singleQuestion();
        sessions.completed = List.of(new ResultSession(sessionA, candidateA, institution, null, null));
        sessions.answers.put(sessionA, List.of(new ResultAnswer(q1, List.of("A"), false)));
        sessions.registered = 1;
        sessions.started = 1;

        service.compute(exam);
        service.compute(exam);

        assertThat(results.stored).hasSize(1);
        assertThat(results.stored.get(0).getScore().total()).isEqualByComparingTo("1");
    }

    @Test
    void getForSessionReturnsTheCandidatesOwnResult() {
        UUID q1 = questions.singleQuestion();
        sessions.completed = List.of(new ResultSession(sessionA, candidateA, institution, null, null));
        sessions.answers.put(sessionA, List.of(new ResultAnswer(q1, List.of("A"), false)));
        service.compute(exam);

        CandidateResultResponse response = service.getForSession(sessionA, candidateA);

        assertThat(response.sessionId()).isEqualTo(sessionA);
        assertThat(response.totalScore()).isEqualByComparingTo("1");
        assertThat(response.showCorrectAnswers()).isTrue();
    }

    @Test
    void getForSessionRejectsAnotherCandidatesSession() {
        UUID q1 = questions.singleQuestion();
        sessions.completed = List.of(new ResultSession(sessionA, candidateA, institution, null, null));
        sessions.answers.put(sessionA, List.of(new ResultAnswer(q1, List.of("A"), false)));
        service.compute(exam);

        assertThatThrownBy(() -> service.getForSession(sessionA, candidateB))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("RESULT_NOT_YET_COMPUTED"));
    }

    @Test
    void getForSessionFailsWhenResultsAreNotReady() {
        assertThatThrownBy(() -> service.getForSession(UUID.randomUUID(), candidateA))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("RESULT_NOT_YET_COMPUTED"));
    }

    static class InMemoryResults implements ResultRepository {

        final List<CandidateResult> stored = new ArrayList<>();
        final Map<UUID, ExamSummary> summaryByExam = new HashMap<>();

        @Override
        public void saveAll(List<CandidateResult> candidates) {
            for (CandidateResult result : candidates) {
                stored.removeIf(r -> r.getSessionId().equals(result.getSessionId()));
                stored.add(result);
            }
        }

        @Override
        public void saveSummary(ExamSummary summary) {
            summaryByExam.put(summary.examId(), summary);
        }

        @Override
        public Optional<CandidateResult> findBySessionId(UUID sessionId) {
            return stored.stream().filter(r -> r.getSessionId().equals(sessionId)).findFirst();
        }

        @Override
        public List<CandidateResult> findByExamId(UUID examId) {
            return stored.stream().filter(r -> r.getExamId().equals(examId)).toList();
        }

        @Override
        public Optional<ExamSummary> findSummaryByExamId(UUID examId) {
            return Optional.ofNullable(summaryByExam.get(examId));
        }
    }

    static class FakeSessions implements ResultSessionPort {

        List<ResultSession> completed = List.of();
        final Map<UUID, List<ResultAnswer>> answers = new HashMap<>();
        int registered;
        int started;

        @Override
        public List<ResultSession> getCompletedSessions(UUID examId) {
            return completed;
        }

        @Override
        public List<ResultAnswer> getAnswers(UUID sessionId) {
            return answers.getOrDefault(sessionId, List.of());
        }

        @Override
        public int getRegisteredCandidateCount(UUID examId) {
            return registered;
        }

        @Override
        public int getStartedSessionCount(UUID examId) {
            return started;
        }
    }

    static class FakeQuestions implements ResultQuestionPort {

        UUID single = UUID.randomUUID();
        UUID multi = UUID.randomUUID();

        UUID singleQuestion() {
            return single;
        }

        UUID multiQuestion() {
            return multi;
        }

        @Override
        public List<ResultQuestion> getActiveQuestions(UUID examId) {
            return List.of(
                    new ResultQuestion(single, QuestionType.MCQ_SINGLE, Set.of("A"), null),
                    new ResultQuestion(multi, QuestionType.MCQ_MULTI, Set.of("A", "B"), null));
        }
    }

    static class FakeExams implements ResultExamPort {

        ResultExamConfig config = new ResultExamConfig(BigDecimal.ONE, true);

        @Override
        public ResultExamConfig getConfig(UUID examId) {
            return config;
        }

        @Override
        public String examName(UUID examId) {
            return "Midterm";
        }

        @Override
        public void assertVisible(UUID examId) {
            // no-op
        }
    }
}
