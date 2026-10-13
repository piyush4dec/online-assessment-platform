package com.chalknboard.result.application;

import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.ExamResult;
import com.chalknboard.result.domain.ExamSummary;
import com.chalknboard.result.domain.ResultExamConfig;
import com.chalknboard.result.domain.ResultRepository;
import com.chalknboard.result.domain.ResultSession;
import com.chalknboard.result.domain.ResultSessionPort;
import com.chalknboard.result.domain.ResultQuestionPort;
import com.chalknboard.result.domain.ResultExamPort;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.MetricsRecorder;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates result computation and reads. All scoring maths lives in {@link ExamResult}; this
 * class only loads inputs through ACL ports, persists, and enforces access.
 */
@Service
@Transactional
public class ResultApplicationService implements ComputeResultsUseCase, GetCandidateResultUseCase {

    private final ResultRepository results;
    private final ResultSessionPort sessions;
    private final ResultQuestionPort questions;
    private final ResultExamPort exams;
    private final AppClock clock;
    private final MetricsRecorder metrics;

    private static final Logger log = LoggerFactory.getLogger(ResultApplicationService.class);

    public ResultApplicationService(ResultRepository results, ResultSessionPort sessions,
                                    ResultQuestionPort questions, ResultExamPort exams, AppClock clock,
                                    MetricsRecorder metrics) {
        this.results = Objects.requireNonNull(results);
        this.sessions = Objects.requireNonNull(sessions);
        this.questions = Objects.requireNonNull(questions);
        this.exams = Objects.requireNonNull(exams);
        this.clock = Objects.requireNonNull(clock);
        this.metrics = Objects.requireNonNull(metrics);
    }

    @Override
    public void compute(UUID examId) {
        ResultExamConfig config = exams.getConfig(examId);
        ExamResult computation = ExamResult.forExam(examId, config, questions.getActiveQuestions(examId));
        Instant now = clock.now();

        List<CandidateResult> computed = new ArrayList<>();
        for (ResultSession session : sessions.getCompletedSessions(examId)) {
            computed.add(computation.score(session, sessions.getAnswers(session.sessionId()), now));
        }
        ExamResult.assignRanks(computed);
        results.saveAll(computed);

        ExamSummary summary = computation.summarise(computed, sessions.getRegisteredCandidateCount(examId),
                sessions.getStartedSessionCount(examId), now);
        results.saveSummary(summary);
        log.info("Results computed examId={} sessions={}", examId, computed.size());
        metrics.resultsComputed(computed.size());
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateResultResponse getForSession(UUID sessionId, UUID requesterCandidateId) {
        CandidateResult result = results.findBySessionId(sessionId)
                .orElseThrow(() -> new BusinessRuleException("RESULT_NOT_YET_COMPUTED",
                        "Results are not ready yet"));
        if (requesterCandidateId != null && !requesterCandidateId.equals(result.getCandidateId())) {
            // Do not reveal that a result exists for someone else's session.
            throw new BusinessRuleException("RESULT_NOT_YET_COMPUTED", "Results are not ready yet");
        }
        boolean showCorrectAnswers = exams.getConfig(result.getExamId()).showCorrectAnswers();
        return CandidateResultResponse.from(result, showCorrectAnswers);
    }
}
