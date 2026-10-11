package com.chalknboard.result.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamResultTest {

    private static final UUID EXAM = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();
    private static final UUID CANDIDATE = UUID.randomUUID();
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final Instant COMPUTED_AT = Instant.parse("2026-10-11T10:00:00Z");

    private static final ResultExamConfig CONFIG = new ResultExamConfig(BigDecimal.ONE, true);

    private final ResultQuestion single = question(QuestionType.MCQ_SINGLE, Set.of("A"), null);
    private final ResultQuestion multi = question(QuestionType.MCQ_MULTI, Set.of("A", "B"), null);
    private final ResultQuestion trueFalse = question(QuestionType.TRUE_FALSE, Set.of("T"), new BigDecimal("3"));

    @Test
    void scoresCorrectWrongAndUnansweredAnswers() {
        ExamResult exam = ExamResult.forExam(EXAM, CONFIG, List.of(single, multi, trueFalse));
        ResultSession session = new ResultSession(SESSION, CANDIDATE, INSTITUTION,
                Instant.parse("2026-10-11T09:00:00Z"), Instant.parse("2026-10-11T09:05:00Z"));

        CandidateResult result = exam.score(session, List.of(
                new ResultAnswer(single.id(), List.of("A"), false),
                new ResultAnswer(multi.id(), List.of("A"), false),
                new ResultAnswer(trueFalse.id(), List.of("F"), false)), COMPUTED_AT);

        // single (1) + multi partial (1) + true/false wrong (0)
        assertThat(result.getScore().total()).isEqualByComparingTo("2");
        assertThat(result.getScore().maxPossible()).isEqualByComparingTo("6"); // 1 + 2 (multi) + 3 (override)
        assertThat(result.getScore().percentage()).isEqualByComparingTo("33.33");
        assertThat(result.getBreakdown().correct()).isEqualTo(2);
        assertThat(result.getBreakdown().incorrect()).isEqualTo(1);
        assertThat(result.getBreakdown().unanswered()).isZero();
        assertThat(result.getTimeTakenSecs()).isEqualTo(300);
        assertThat(result.getRank()).isNull();
    }

    @Test
    void missingAnswerCountsAsUnanswered() {
        ExamResult exam = ExamResult.forExam(EXAM, CONFIG, List.of(single));
        ResultSession session = new ResultSession(SESSION, CANDIDATE, INSTITUTION, null, null);

        CandidateResult result = exam.score(session, List.of(), COMPUTED_AT);

        assertThat(result.getScore().total()).isEqualByComparingTo("0");
        assertThat(result.getBreakdown().unanswered()).isEqualTo(1);
        assertThat(result.getBreakdown().correct()).isZero();
        assertThat(result.getBreakdown().incorrect()).isZero();
        assertThat(result.getTimeTakenSecs()).isZero();
    }

    @Test
    void anExamWithNoQuestionsYieldsZeroPercentageNotDivideByZero() {
        ExamResult exam = ExamResult.forExam(EXAM, CONFIG, List.of());
        ResultSession session = new ResultSession(SESSION, CANDIDATE, INSTITUTION, null, null);

        CandidateResult result = exam.score(session, List.of(), COMPUTED_AT);

        assertThat(result.getScore().maxPossible()).isEqualByComparingTo("0");
        assertThat(result.getScore().percentage()).isEqualByComparingTo("0");
    }

    @Test
    void assignRanksUsesCompetitionRankingAndStrictlyLowerPercentile() {
        CandidateResult top = result("9");
        CandidateResult middle = result("5");
        CandidateResult bottom = result("5");

        ExamResult.assignRanks(List.of(top, middle, bottom));

        assertThat(top.getRank()).isEqualTo(1);
        assertThat(top.getPercentile()).isEqualByComparingTo("66.67");
        assertThat(middle.getRank()).isEqualTo(2);
        assertThat(middle.getPercentile()).isEqualByComparingTo("0.00");
        assertThat(bottom.getRank()).isEqualTo(2);
    }

    @Test
    void summaryAggregatesParticipationAndScores() {
        ExamResult exam = ExamResult.forExam(EXAM, CONFIG, List.of(single));
        List<CandidateResult> results = List.of(result("9"), result("5"));

        ExamSummary summary = exam.summarise(results, 10, 4, COMPUTED_AT);

        assertThat(summary.totalRegistered()).isEqualTo(10);
        assertThat(summary.totalStarted()).isEqualTo(4);
        assertThat(summary.totalCompleted()).isEqualTo(2);
        assertThat(summary.totalNotStarted()).isEqualTo(6);
        assertThat(summary.avgScore()).isEqualByComparingTo("7.00");
        assertThat(summary.highestScore()).isEqualByComparingTo("9");
        assertThat(summary.lowestScore()).isEqualByComparingTo("5");
    }

    private static ResultQuestion question(QuestionType type, Set<String> correct, BigDecimal override) {
        return new ResultQuestion(UUID.randomUUID(), type, correct, override);
    }

    private static CandidateResult result(String total) {
        return CandidateResult.compute(INSTITUTION, EXAM, UUID.randomUUID(), UUID.randomUUID(),
                Score.compute(new BigDecimal(total), new BigDecimal("10")),
                new ScoreBreakdown(1, 0, 0), 60, COMPUTED_AT);
    }
}
