package com.chalknboard.exam.application.usecase;

import com.chalknboard.exam.application.dto.CreateExamCommand;
import com.chalknboard.exam.application.dto.ExamResponse;
import com.chalknboard.exam.application.dto.UpdateExamCommand;
import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.model.ExamWindow;
import com.chalknboard.exam.domain.ports.in.ArchiveExamUseCase;
import com.chalknboard.exam.domain.ports.in.CreateExamUseCase;
import com.chalknboard.exam.domain.ports.in.ExamSchedulerUseCase;
import com.chalknboard.exam.domain.ports.in.ForceCloseExamUseCase;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.exam.domain.ports.in.PauseExamUseCase;
import com.chalknboard.exam.domain.ports.in.PublishExamUseCase;
import com.chalknboard.exam.domain.ports.in.ResumeExamUseCase;
import com.chalknboard.exam.domain.ports.in.UpdateExamUseCase;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.CandidateCountPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.QuestionCountPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.SessionLifecyclePort;
import com.chalknboard.exam.domain.ports.out.ExamRepository;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.JobQueue.JobType;
import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ExamApplicationService implements CreateExamUseCase, UpdateExamUseCase, GetExamUseCase,
        PublishExamUseCase, PauseExamUseCase, ResumeExamUseCase, ForceCloseExamUseCase,
        ArchiveExamUseCase, ExamSchedulerUseCase {

    /** Reminder cadence (HLD §8.3): an exam is reminded once, in the 5-minute slice ending 24 h before start. */
    static final Duration REMINDER_SLICE = Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(ExamApplicationService.class);

    private final ExamRepository examRepository;
    private final ExamStateCache examStateCache;
    private final JobQueue jobQueue;
    private final AppClock clock;
    private final QuestionCountPort questionCount;
    private final CandidateCountPort candidateCount;
    private final SessionLifecyclePort sessions;
    private final MetricsRecorder metrics;

    public ExamApplicationService(ExamRepository examRepository,
                                  ExamStateCache examStateCache,
                                  JobQueue jobQueue,
                                  AppClock clock,
                                  QuestionCountPort questionCount,
                                  CandidateCountPort candidateCount,
                                  SessionLifecyclePort sessions,
                                  MetricsRecorder metrics) {
        this.examRepository = examRepository;
        this.examStateCache = examStateCache;
        this.jobQueue = jobQueue;
        this.clock = clock;
        this.questionCount = questionCount;
        this.candidateCount = candidateCount;
        this.sessions = sessions;
        this.metrics = metrics;
    }

    @Override
    public ExamResponse create(CreateExamCommand command, UUID createdBy) {
        Exam exam = Exam.create(TenantContext.require(), command.name(), command.examType(),
                command.instructions(), command.config(), command.window(), createdBy, clock.now());
        Exam saved = examRepository.save(exam);
        log.info("Exam created examId={} name='{}'", saved.getId(), command.name());
        metrics.examCreated();
        return ExamResponse.from(saved);
    }

    @Override
    public ExamResponse update(UUID examId, UpdateExamCommand command) {
        Exam exam = requireOwned(examId);
        exam.edit(command.name(), command.instructions(), command.config(), command.window(), clock.now());
        return ExamResponse.from(examRepository.save(exam));
    }

    @Override
    @Transactional(readOnly = true)
    public ExamResponse get(UUID examId) {
        return ExamResponse.from(requireOwned(examId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExamResponse> list(ExamState statusFilter) {
        return examRepository.findByInstitution(TenantContext.require()).stream()
                .filter(e -> statusFilter == null || e.getStatus() == statusFilter)
                .sorted(Comparator.comparing(Exam::getCreatedAt).reversed())
                .map(ExamResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ExamResponse getForRuntime(UUID examId) {
        return examRepository.findById(examId)
                .map(ExamResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", examId));
    }

    @Override
    public void publish(UUID examId) {
        Exam exam = requireOwned(examId);
        if (exam.getStatus() != ExamState.DRAFT) {
            throw new BusinessRuleException("EXAM_NOT_IN_STATE_DRAFT");
        }
        int questions = questionCount.countActive(examId);
        int candidates = candidateCount.countRegistered(examId);
        if (questions == 0) {
            throw new BusinessRuleException("EXAM_HAS_NO_QUESTIONS");
        }
        if (candidates == 0) {
            throw new BusinessRuleException("EXAM_HAS_NO_CANDIDATES");
        }

        exam.publish(clock.now());
        examRepository.save(exam);
        examStateCache.putState(examId, ExamState.PUBLISHED);
        jobQueue.enqueue(JobType.SEND_INVITATION_BATCH, Map.of("examId", examId.toString()));
        log.info("Exam published examId={} questions={} candidates={}", examId, questions, candidates);
        metrics.examPublished();
    }

    @Override
    public void pause(UUID examId, UUID adminId) {
        Exam exam = requireOwned(examId);
        Instant now = clock.now();
        exam.pause(now);
        examRepository.save(exam);
        examStateCache.putState(examId, ExamState.PAUSED);
        examStateCache.putPausedAt(examId, now.toEpochMilli());
        logAdminEvent(examId, adminId, "EXAM_PAUSED");
        log.info("Exam paused examId={} adminId={}", examId, adminId);
        metrics.examPaused();
    }

    @Override
    public void resume(UUID examId, UUID adminId) {
        Exam exam = requireOwned(examId);
        Instant now = clock.now();
        long pausedAt = examStateCache.getPausedAt(examId)
                .orElseThrow(() -> new BusinessRuleException("EXAM_NOT_PAUSED"));
        exam.resume(now);
        examRepository.save(exam);
        examStateCache.clearPausedAt(examId);
        examStateCache.putState(examId, ExamState.LIVE);
        sessions.shiftTimers(examId, now.toEpochMilli() - pausedAt);
        logAdminEvent(examId, adminId, "EXAM_RESUMED");
        log.info("Exam resumed examId={} adminId={}", examId, adminId);
        metrics.examResumed();
    }

    @Override
    public void forceClose(UUID examId, UUID adminId) {
        Exam exam = requireOwned(examId);
        exam.complete(clock.now());
        examRepository.save(exam);
        examStateCache.putState(examId, ExamState.COMPLETED);
        sessions.autoSubmitAll(examId);
        jobQueue.enqueue(JobType.COMPUTE_RESULTS, Map.of("examId", examId.toString()));
        logAdminEvent(examId, adminId, "EXAM_FORCE_CLOSED");
        log.info("Exam force-closed examId={} adminId={}", examId, adminId);
        metrics.examForceClosed();
    }

    @Override
    public void archive(UUID examId) {
        Exam exam = requireOwned(examId);
        exam.archive(clock.now());
        examRepository.save(exam);
        log.info("Exam archived examId={}", examId);
        metrics.examArchived();
    }

    @Override
    public int activateDueExams() {
        Instant now = clock.now();
        int changed = 0;
        for (Exam exam : examRepository.findByStatusIn(List.of(ExamState.PUBLISHED, ExamState.SCHEDULED))) {
            ExamState before = exam.getStatus();
            exam.activateIfDue(now);
            if (exam.getStatus() != before) {
                examRepository.save(exam);
                examStateCache.putState(exam.getId(), exam.getStatus());
                changed++;
            }
        }
        return changed;
    }

    @Override
    public int completeExpiredExams() {
        Instant now = clock.now();
        int completed = 0;
        for (Exam exam : examRepository.findByStatusIn(List.of(ExamState.LIVE, ExamState.PAUSED))) {
            if (!exam.isPastWindow(now)) {
                continue;
            }
            exam.complete(now);
            examRepository.save(exam);
            examStateCache.putState(exam.getId(), ExamState.COMPLETED);
            sessions.autoSubmitAll(exam.getId());
            jobQueue.enqueue(JobType.COMPUTE_RESULTS, Map.of("examId", exam.getId().toString()));
            completed++;
        }
        return completed;
    }

    @Override
    public int enqueueReminders() {
        Instant now = clock.now();
        Instant sliceStart = now.plus(ExamWindow.REMINDER_LEAD).minus(REMINDER_SLICE);
        Instant sliceEnd = now.plus(ExamWindow.REMINDER_LEAD);
        int enqueued = 0;
        for (Exam exam : examRepository.findByStatusIn(List.of(ExamState.PUBLISHED, ExamState.SCHEDULED))) {
            ExamWindow window = exam.getWindow();
            if (window == null || !exam.getConfig().sendReminder()) {
                continue;
            }
            if (window.startAt().isAfter(sliceStart) && !window.startAt().isAfter(sliceEnd)) {
                jobQueue.enqueue(JobType.SEND_REMINDER_BATCH, Map.of("examId", exam.getId().toString()));
                enqueued++;
            }
        }
        return enqueued;
    }

    private void logAdminEvent(UUID examId, UUID adminId, String eventType) {
        jobQueue.enqueue(JobType.LOG_ACTIVITY_EVENT, Map.of(
                "examId", examId.toString(),
                "actorId", Objects.toString(adminId, ""),
                "actorType", "ADMIN",
                "eventType", eventType,
                "occurredAt", String.valueOf(clock.nowEpochMs())));
    }

    /** Loads an exam and enforces tenant ownership. Wrong tenant and missing look identical (404). */
    private Exam requireOwned(UUID examId) {
        UUID tenant = TenantContext.require();
        return examRepository.findById(examId)
                .filter(e -> e.getInstitutionId().equals(tenant))
                .orElseThrow(() -> new ResourceNotFoundException("Exam", examId));
    }
}
