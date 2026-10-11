package com.chalknboard.result.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Scoring root. Holds the exam's questions and settings and turns completed attempts into
 * {@link CandidateResult}s. Pure computation — no persistence, no framework.
 */
public final class ExamResult {

    private final UUID examId;
    private final ResultExamConfig config;
    private final List<ResultQuestion> questions;

    private ExamResult(UUID examId, ResultExamConfig config, List<ResultQuestion> questions) {
        this.examId = examId;
        this.config = config;
        this.questions = List.copyOf(questions);
    }

    public static ExamResult forExam(UUID examId, ResultExamConfig config, List<ResultQuestion> questions) {
        return new ExamResult(examId, config, questions);
    }

    /** Scores one completed attempt against the current question set. */
    public CandidateResult score(ResultSession session, List<ResultAnswer> answers, Instant computedAt) {
        BigDecimal maxScore = questions.stream()
                .map(q -> q.maxScore(config.marksPerCorrect()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal total = BigDecimal.ZERO;
        int correct = 0;
        int incorrect = 0;
        int unanswered = 0;

        for (ResultQuestion question : questions) {
            ResultAnswer answer = answers.stream()
                    .filter(a -> a.questionId().equals(question.id()))
                    .findFirst()
                    .orElseGet(() -> new ResultAnswer(question.id(), List.of(), true));

            BigDecimal points = question.scoreAnswer(answer.selectedOptions(), config.marksPerCorrect());
            total = total.add(points);

            if (answer.unanswered()) {
                unanswered++;
            } else if (points.compareTo(BigDecimal.ZERO) > 0) {
                correct++;
            } else {
                incorrect++;
            }
        }

        Integer timeTakenSecs = timeTaken(session);
        return CandidateResult.compute(session.institutionId(), examId, session.sessionId(), session.candidateId(),
                Score.compute(total, maxScore), new ScoreBreakdown(correct, incorrect, unanswered),
                timeTakenSecs, computedAt);
    }

    public ExamSummary summarise(List<CandidateResult> results, int totalRegistered, int totalStarted,
                                 Instant computedAt) {
        return ExamSummary.compute(examId, results, totalRegistered, totalStarted, computedAt);
    }

    /**
     * Assigns each result a competition rank (1 = best, ties share the lower rank number) and a
     * percentile (share of the cohort scoring strictly lower).
     */
    public static void assignRanks(List<CandidateResult> results) {
        int count = results.size();
        for (CandidateResult result : results) {
            BigDecimal own = result.getScore().total();
            long higher = results.stream().filter(r -> r.getScore().total().compareTo(own) > 0).count();
            long lower = results.stream().filter(r -> r.getScore().total().compareTo(own) < 0).count();
            BigDecimal percentile = count == 0
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(lower * 100L).divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
            result.assignRank((int) higher + 1, percentile);
        }
    }

    private static Integer timeTaken(ResultSession session) {
        if (session.startedAt() == null || session.completedAt() == null) {
            return 0;
        }
        return (int) Duration.between(session.startedAt(), session.completedAt()).toSeconds();
    }
}
