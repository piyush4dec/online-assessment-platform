package com.chalknboard.result.application;

import com.chalknboard.result.application.internal.ReportApplicationService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.ExamSummary;
import com.chalknboard.result.domain.QuestionAnalysisReport;
import com.chalknboard.result.domain.RankListReport;
import com.chalknboard.result.domain.ReportCandidatePort;
import com.chalknboard.result.domain.ReportFormatter;
import com.chalknboard.result.domain.ReportJob;
import com.chalknboard.result.domain.ReportLock;
import com.chalknboard.result.domain.ReportRepository;
import com.chalknboard.result.domain.ReportStatus;
import com.chalknboard.result.domain.ReportStorage;
import com.chalknboard.result.domain.ReportType;
import com.chalknboard.result.domain.ResultAnswer;
import com.chalknboard.result.domain.ResultExamConfig;
import com.chalknboard.result.domain.ResultExamPort;
import com.chalknboard.result.domain.ResultQuestion;
import com.chalknboard.result.domain.ResultQuestionPort;
import com.chalknboard.result.domain.ResultRepository;
import com.chalknboard.result.domain.ResultSession;
import com.chalknboard.result.domain.ResultSessionPort;
import com.chalknboard.result.domain.Score;
import com.chalknboard.result.domain.ScoreBreakdown;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.JobQueue.JobType;
import com.chalknboard.shared.domain.QuestionType;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReportApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-11T10:00:00Z");

    private final UUID exam = UUID.randomUUID();
    private final UUID institution = UUID.randomUUID();
    private final UUID candidateA = UUID.randomUUID();
    private final UUID candidateB = UUID.randomUUID();
    private final UUID sessionA = UUID.randomUUID();
    private final UUID sessionB = UUID.randomUUID();
    private final UUID sessionC = UUID.randomUUID();

    private final InMemoryResults results = new InMemoryResults();
    private final FakeSessions sessions = new FakeSessions();
    private final FakeQuestions questions = new FakeQuestions();
    private final FakeExams exams = new FakeExams();
    private final FakeCandidates candidates = new FakeCandidates();
    private final InMemoryReports reports = new InMemoryReports();
    private final InMemoryStorage storage = new InMemoryStorage();
    private final FakeLock lock = new FakeLock();
    private final StubFormatter formatter = new StubFormatter();
    private final RecordingJobs jobs = new RecordingJobs();

    private final ReportApplicationService service = new ReportApplicationService(results, sessions, questions,
            exams, candidates, reports, storage, lock, formatter, jobs,
            new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)));

    @Test
    void summaryReturnsTheStoredSummary() {
        results.summaryByExam.put(exam, ExamSummary.reconstitute(UUID.randomUUID(), exam, 10, 4, 3, 6,
                new BigDecimal("7.50"), new BigDecimal("9.00"), new BigDecimal("5.00"), NOW));

        ExamSummaryResponse response = service.summary(exam);

        assertThat(response.totalRegistered()).isEqualTo(10);
        assertThat(response.totalCompleted()).isEqualTo(3);
        assertThat(response.avgScore()).isEqualByComparingTo("7.50");
    }

    @Test
    void summaryFailsWhenResultsHaveNotBeenComputed() {
        assertThatThrownBy(() -> service.summary(exam))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("RESULTS_NOT_COMPUTED"));
    }

    @Test
    void rankListIsOrderedLabelledAndPaginated() {
        results.stored.add(result(sessionA, candidateA, 2, "4.00"));
        results.stored.add(result(sessionB, candidateB, 1, "9.00"));
        candidates.identities.put(candidateA, new ReportCandidatePort.CandidateIdentity(
                candidateA, "Asha Rao", "R-1"));
        candidates.identities.put(candidateB, new ReportCandidatePort.CandidateIdentity(
                candidateB, "Bilal Khan", "R-2"));

        PageResult<RankListEntry> firstPage = service.rankList(exam, 0, 1);

        assertThat(firstPage.total()).isEqualTo(2);
        assertThat(firstPage.items()).hasSize(1);
        RankListEntry top = firstPage.items().get(0);
        assertThat(top.rank()).isEqualTo(1);
        assertThat(top.candidateId()).isEqualTo(candidateB);
        assertThat(top.candidateName()).isEqualTo("Bilal Khan");
        assertThat(top.rollNumber()).isEqualTo("R-2");

        PageResult<RankListEntry> secondPage = service.rankList(exam, 1, 1);
        assertThat(secondPage.items().get(0).candidateId()).isEqualTo(candidateA);
    }

    @Test
    void questionAnalysisClassifiesCorrectIncorrectAndUnanswered() {
        UUID question = questions.question;
        sessions.completed = List.of(
                new ResultSession(sessionA, candidateA, institution, null, null),
                new ResultSession(sessionB, candidateB, institution, null, null),
                new ResultSession(sessionC, UUID.randomUUID(), institution, null, null));
        sessions.answers.put(sessionA, List.of(new ResultAnswer(question, List.of("A"), false)));
        sessions.answers.put(sessionB, List.of(new ResultAnswer(question, List.of("B"), false)));
        sessions.answers.put(sessionC, List.of());
        exams.config = new ResultExamConfig(BigDecimal.ONE, true);

        List<QuestionAnalysisEntry> analysis = service.questionAnalysis(exam);

        assertThat(analysis).hasSize(1);
        QuestionAnalysisEntry entry = analysis.get(0);
        assertThat(entry.questionId()).isEqualTo(question);
        assertThat(entry.correctCount()).isEqualTo(1);
        assertThat(entry.incorrectCount()).isEqualTo(1);
        assertThat(entry.unansweredCount()).isEqualTo(1);
        assertThat(entry.accuracy()).isEqualByComparingTo("50.00");
    }

    @Test
    void requestSavesAPendingJobAndEnqueuesGeneration() {
        ReportExportResponse response = service.request(exam, ReportType.RANK_LIST);

        assertThat(response.jobId()).isNotNull();
        assertThat(reports.byId.get(response.jobId()).getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(jobs.types).containsExactly(JobType.GENERATE_REPORT_CSV);
        assertThat(jobs.payloads.get(0))
                .containsEntry("examId", exam.toString())
                .containsEntry("reportType", "RANK_LIST")
                .containsEntry("jobId", response.jobId().toString());
    }

    @Test
    void generateBuildsStoresAndCompletesTheJob() {
        results.stored.add(result(sessionA, candidateA, 1, "9.00"));
        UUID jobId = service.request(exam, ReportType.RANK_LIST).jobId();

        service.generate(exam, ReportType.RANK_LIST, jobId);

        assertThat(lock.keys()).containsExactly("report:lock:" + jobId);
        assertThat(formatter.rankListReports).hasSize(1);
        assertThat(formatter.rankListReports.get(0).examName()).isEqualTo("Midterm");
        assertThat(storage.content).contains("rank-list-csv");
        ReportJob job = reports.byId.get(jobId);
        assertThat(job.getStatus()).isEqualTo(ReportStatus.READY);
        assertThat(job.getUrl()).isEqualTo("http://reports/" + jobId + ".csv");
    }

    @Test
    void generateSkipsWhenTheLockIsAlreadyHeld() {
        lock.acquire = false;
        UUID jobId = service.request(exam, ReportType.RANK_LIST).jobId();

        service.generate(exam, ReportType.RANK_LIST, jobId);

        assertThat(formatter.rankListReports).isEmpty();
        assertThat(reports.byId.get(jobId).getStatus()).isEqualTo(ReportStatus.PENDING);
    }

    @Test
    void generateMarksTheJobFailedWhenStorageThrows() {
        storage.fail = true;
        UUID jobId = service.request(exam, ReportType.QUESTION_ANALYSIS).jobId();

        service.generate(exam, ReportType.QUESTION_ANALYSIS, jobId);

        ReportJob job = reports.byId.get(jobId);
        assertThat(job.getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(job.getErrorMessage()).isEqualTo("storage down");
    }

    @Test
    void exportStatusReturnsTheStatusForTheOwningExamOnly() {
        UUID jobId = service.request(exam, ReportType.RANK_LIST).jobId();
        service.generate(exam, ReportType.RANK_LIST, jobId);

        ReportExportStatus status = service.exportStatus(exam, jobId);

        assertThat(status.status()).isEqualTo("READY");
        assertThat(status.url()).contains(jobId.toString());

        assertThatThrownBy(() -> service.exportStatus(UUID.randomUUID(), jobId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.exportStatus(exam, UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void adminReadsRejectExamsOutsideTheTenant() {
        exams.visible = false;

        assertThatThrownBy(() -> service.summary(exam)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.rankList(exam, 0, 20)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.questionAnalysis(exam)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.request(exam, ReportType.RANK_LIST))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private CandidateResult result(UUID sessionId, UUID candidateId, Integer rank, String total) {
        return CandidateResult.reconstitute(UUID.randomUUID(), institution, exam, sessionId, candidateId,
                new Score(new BigDecimal(total), new BigDecimal("10.00"), new BigDecimal(total + "0")),
                new ScoreBreakdown(1, 0, 0), 60, NOW, rank, BigDecimal.ZERO);
    }

    static class InMemoryResults implements ResultRepository {

        final List<CandidateResult> stored = new ArrayList<>();
        final Map<UUID, ExamSummary> summaryByExam = new HashMap<>();

        @Override
        public void saveAll(List<CandidateResult> candidates) {
            stored.addAll(candidates);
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

        final UUID question = UUID.randomUUID();

        @Override
        public List<ResultQuestion> getActiveQuestions(UUID examId) {
            return List.of(new ResultQuestion(question, QuestionType.MCQ_SINGLE, Set.of("A"), null));
        }
    }

    static class FakeExams implements ResultExamPort {

        ResultExamConfig config = new ResultExamConfig(BigDecimal.ONE, true);
        String name = "Midterm";
        boolean visible = true;

        @Override
        public ResultExamConfig getConfig(UUID examId) {
            return config;
        }

        @Override
        public String examName(UUID examId) {
            return name;
        }

        @Override
        public void assertVisible(UUID examId) {
            if (!visible) {
                throw new ResourceNotFoundException("Exam", examId);
            }
        }
    }

    static class FakeCandidates implements ReportCandidatePort {

        final Map<UUID, CandidateIdentity> identities = new LinkedHashMap<>();

        @Override
        public Map<UUID, CandidateIdentity> identities(UUID examId) {
            return identities;
        }
    }

    static class InMemoryReports implements ReportRepository {

        final Map<UUID, ReportJob> byId = new LinkedHashMap<>();

        @Override
        public ReportJob save(ReportJob job) {
            byId.put(job.getId(), job);
            return job;
        }

        @Override
        public Optional<ReportJob> findById(UUID jobId) {
            return Optional.ofNullable(byId.get(jobId));
        }
    }

    static class InMemoryStorage implements ReportStorage {

        String content;
        boolean fail;

        @Override
        public String store(UUID jobId, String content) {
            if (fail) {
                throw new IllegalStateException("storage down");
            }
            this.content = content;
            return "http://reports/" + jobId + ".csv";
        }
    }

    static class FakeLock implements ReportLock {

        boolean acquire = true;
        private final List<String> keys = new ArrayList<>();

        @Override
        public boolean tryAcquire(String key) {
            keys.add(key);
            return acquire;
        }

        List<String> keys() {
            return keys;
        }
    }

    static class StubFormatter implements ReportFormatter {

        final List<RankListReport> rankListReports = new ArrayList<>();

        @Override
        public String rankListCsv(RankListReport report) {
            rankListReports.add(report);
            return "rank-list-csv";
        }

        @Override
        public String questionAnalysisCsv(QuestionAnalysisReport report) {
            return "question-analysis-csv";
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
}
