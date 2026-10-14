package com.chalknboard.result.application.internal;

import com.chalknboard.result.application.CandidateResultResponse;
import com.chalknboard.result.application.ExamSummaryResponse;
import com.chalknboard.result.application.GenerateReportUseCase;
import com.chalknboard.result.application.GetReportUseCase;
import com.chalknboard.result.application.PageResult;
import com.chalknboard.result.application.QuestionAnalysisEntry;
import com.chalknboard.result.application.RankListEntry;
import com.chalknboard.result.application.ReportExportResponse;
import com.chalknboard.result.application.ReportExportStatus;
import com.chalknboard.result.application.RequestExportUseCase;
import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.ExamSummary;
import com.chalknboard.result.domain.QuestionAnalysisReport;
import com.chalknboard.result.domain.RankListReport;
import com.chalknboard.result.domain.ReportCandidatePort;
import com.chalknboard.result.domain.ReportCandidatePort.CandidateIdentity;
import com.chalknboard.result.domain.ReportFormatter;
import com.chalknboard.result.domain.ReportJob;
import com.chalknboard.result.domain.ReportLock;
import com.chalknboard.result.domain.ReportRepository;
import com.chalknboard.result.domain.ReportStorage;
import com.chalknboard.result.domain.ReportType;
import com.chalknboard.result.domain.ResultAnswer;
import com.chalknboard.result.domain.ResultExamPort;
import com.chalknboard.result.domain.ResultQuestion;
import com.chalknboard.result.domain.ResultQuestionPort;
import com.chalknboard.result.domain.ResultRepository;
import com.chalknboard.result.domain.ResultSession;
import com.chalknboard.result.domain.ResultSessionPort;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin report reads and the async export pipeline for the result context. Reads reuse the same
 * result/session/question/candidate ports as scoring; nothing here reaches into another context's
 * tables.
 */
@Service
@Transactional
public class ReportApplicationService implements GetReportUseCase, RequestExportUseCase, GenerateReportUseCase {

    private static final Logger log = LoggerFactory.getLogger(ReportApplicationService.class);
    private static final String EXPORT_LOCK_PREFIX = "report:lock:";
    private static final int ACCURACY_SCALE = 2;

    private final ResultRepository results;
    private final ResultSessionPort sessions;
    private final ResultQuestionPort questions;
    private final ResultExamPort exams;
    private final ReportCandidatePort candidates;
    private final ReportRepository reports;
    private final ReportStorage storage;
    private final ReportLock lock;
    private final ReportFormatter formatter;
    private final JobQueue jobQueue;
    private final AppClock clock;

    public ReportApplicationService(ResultRepository results, ResultSessionPort sessions,
                                    ResultQuestionPort questions, ResultExamPort exams,
                                    ReportCandidatePort candidates, ReportRepository reports,
                                    ReportStorage storage, ReportLock lock, ReportFormatter formatter,
                                    JobQueue jobQueue, AppClock clock) {
        this.results = Objects.requireNonNull(results);
        this.sessions = Objects.requireNonNull(sessions);
        this.questions = Objects.requireNonNull(questions);
        this.exams = Objects.requireNonNull(exams);
        this.candidates = Objects.requireNonNull(candidates);
        this.reports = Objects.requireNonNull(reports);
        this.storage = Objects.requireNonNull(storage);
        this.lock = Objects.requireNonNull(lock);
        this.formatter = Objects.requireNonNull(formatter);
        this.jobQueue = Objects.requireNonNull(jobQueue);
        this.clock = Objects.requireNonNull(clock);
    }

    // ── READS ────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public ExamSummaryResponse summary(UUID examId) {
        exams.assertVisible(examId);
        ExamSummary summary = results.findSummaryByExamId(examId)
                .orElseThrow(() -> new BusinessRuleException("RESULTS_NOT_COMPUTED",
                        "Results have not been computed for this exam yet"));
        return ExamSummaryResponse.from(summary);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<RankListEntry> rankList(UUID examId, int page, int size) {
        exams.assertVisible(examId);
        return PageResult.of(rankEntries(examId), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuestionAnalysisEntry> questionAnalysis(UUID examId) {
        exams.assertVisible(examId);
        return analysisEntries(examId);
    }

    @Override
    @Transactional(readOnly = true)
    public ReportExportStatus exportStatus(UUID examId, UUID jobId) {
        exams.assertVisible(examId);
        ReportJob job = reports.findById(jobId)
                .filter(candidate -> candidate.getExamId().equals(examId))
                .orElseThrow(() -> new ResourceNotFoundException("ReportJob", jobId));
        return ReportExportStatus.from(job);
    }

    // ── EXPORT ───────────────────────────────────────────────────

    @Override
    public ReportExportResponse request(UUID examId, ReportType type) {
        exams.assertVisible(examId);
        ReportJob job = reports.save(ReportJob.request(examId, type, clock.now()));
        jobQueue.enqueue(JobQueue.JobType.GENERATE_REPORT_CSV, Map.of(
                "examId", examId.toString(),
                "reportType", type.name(),
                "jobId", job.getId().toString()));
        return new ReportExportResponse(job.getId());
    }

    @Override
    public void generate(UUID examId, ReportType type, UUID jobId) {
        if (!lock.tryAcquire(EXPORT_LOCK_PREFIX + jobId)) {
            log.debug("Report job {} already being processed; skipping duplicate delivery", jobId);
            return;
        }
        ReportJob job = reports.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("ReportJob", jobId));
        job.start();
        reports.save(job);
        try {
            String content = switch (type) {
                case RANK_LIST -> formatter.rankListCsv(rankListReport(examId));
                case QUESTION_ANALYSIS -> formatter.questionAnalysisCsv(questionAnalysisReport(examId));
            };
            String url = storage.store(jobId, content);
            job.complete(url, clock.now());
        } catch (RuntimeException ex) {
            log.error("Report job {} failed", jobId, ex);
            job.fail(Objects.toString(ex.getMessage(), ex.getClass().getSimpleName()), clock.now());
        }
        reports.save(job);
    }

    // ── ASSEMBLY ─────────────────────────────────────────────────

    private List<RankListEntry> rankEntries(UUID examId) {
        Map<UUID, CandidateIdentity> identities = candidates.identities(examId);
        return results.findByExamId(examId).stream()
                .sorted(Comparator.comparing(CandidateResult::getRank,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(result -> toEntry(result, identities.get(result.getCandidateId())))
                .toList();
    }

    private static RankListEntry toEntry(CandidateResult result, @Nullable CandidateIdentity identity) {
        String name = identity == null ? "" : identity.fullName();
        String roll = identity == null ? "" : identity.rollNumber();
        return new RankListEntry(result.getRank(), result.getCandidateId(), name, roll,
                result.getScore().total(), result.getScore().maxPossible(),
                result.getScore().percentage(), result.getPercentile());
    }

    private List<QuestionAnalysisEntry> analysisEntries(UUID examId) {
        List<ResultQuestion> activeQuestions = questions.getActiveQuestions(examId);
        BigDecimal marksPerCorrect = exams.getConfig(examId).marksPerCorrect();
        List<ResultSession> completed = sessions.getCompletedSessions(examId);

        List<QuestionAnalysisEntry> entries = new ArrayList<>();
        for (ResultQuestion question : activeQuestions) {
            int correct = 0;
            int incorrect = 0;
            int unanswered = 0;
            for (ResultSession session : completed) {
                ResultAnswer answer = answerFor(sessions.getAnswers(session.sessionId()), question.id());
                if (answer.unanswered()) {
                    unanswered++;
                } else if (question.scoreAnswer(answer.selectedOptions(), marksPerCorrect)
                        .compareTo(BigDecimal.ZERO) > 0) {
                    correct++;
                } else {
                    incorrect++;
                }
            }
            int answered = correct + incorrect;
            BigDecimal accuracy = answered == 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(correct * 100L).divide(BigDecimal.valueOf(answered),
                            ACCURACY_SCALE, RoundingMode.HALF_UP);
            entries.add(new QuestionAnalysisEntry(question.id(), correct, incorrect, unanswered, accuracy));
        }
        return entries;
    }

    private static ResultAnswer answerFor(List<ResultAnswer> answers, UUID questionId) {
        return answers.stream().filter(a -> a.questionId().equals(questionId)).findFirst()
                .orElseGet(() -> new ResultAnswer(questionId, List.of(), true));
    }

    private RankListReport rankListReport(UUID examId) {
        List<RankListReport.RankListRow> rows = rankEntries(examId).stream()
                .map(entry -> new RankListReport.RankListRow(entry.rank(), entry.candidateName(),
                        entry.rollNumber(), entry.totalScore(), entry.maxPossibleScore(),
                        entry.percentage(), entry.percentile()))
                .toList();
        return new RankListReport(examId, exams.examName(examId), rows);
    }

    private QuestionAnalysisReport questionAnalysisReport(UUID examId) {
        List<QuestionAnalysisReport.QuestionAnalysisRow> rows = analysisEntries(examId).stream()
                .map(entry -> new QuestionAnalysisReport.QuestionAnalysisRow(entry.questionId(),
                        entry.correctCount(), entry.incorrectCount(), entry.unansweredCount(),
                        entry.accuracy()))
                .toList();
        return new QuestionAnalysisReport(examId, exams.examName(examId), rows);
    }
}
