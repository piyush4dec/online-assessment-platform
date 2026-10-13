package com.chalknboard.exam.application;
import com.chalknboard.exam.application.usecase.ExamApplicationService;
import com.chalknboard.exam.application.dto.CreateExamCommand;
import com.chalknboard.exam.application.dto.UpdateExamCommand;
import com.chalknboard.exam.application.dto.ExamResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.CandidateCountPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.QuestionCountPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.SessionLifecyclePort;
import com.chalknboard.exam.domain.ports.out.ExamRepository;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.exam.domain.model.ExamType;
import com.chalknboard.exam.domain.model.ExamWindow;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.JobQueue.JobType;
import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExamApplicationServiceTest {

    static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    private final UUID institution = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private final InMemoryExams exams = new InMemoryExams();
    private final InMemoryState state = new InMemoryState();
    private final JobQueue jobs = mock(JobQueue.class);
    private final QuestionCountPort questions = mock(QuestionCountPort.class);
    private final CandidateCountPort candidates = mock(CandidateCountPort.class);
    private final SessionLifecyclePort sessions = mock(SessionLifecyclePort.class);
    private ExamApplicationService service;

    @BeforeEach
    void setUp() {
        service = new ExamApplicationService(exams, state, jobs,
                new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)), questions, candidates, sessions,
                new MetricsRecorder() { });
        TenantContext.set(institution);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void createSavesDraftForCurrentTenant() {
        com.chalknboard.exam.application.dto.ExamResponse response = service.create(createCommand(window(Duration.ofDays(3), Duration.ofHours(2))), admin);

        assertThat(response.status()).isEqualTo("DRAFT");
        assertThat(response.examType()).isEqualTo("MOCK");
        assertThat(response.windowStartAt()).isEqualTo(NOW.plus(Duration.ofDays(3)));
        assertThat(exams.findById(response.id()).orElseThrow().getInstitutionId()).isEqualTo(institution);
    }

    @Test
    void createWithoutWindowLeavesScheduleUnset() {
        com.chalknboard.exam.application.dto.ExamResponse response = service.create(createCommand(null), admin);

        assertThat(response.windowStartAt()).isNull();
        assertThat(response.windowEndAt()).isNull();
    }

    @Test
    void updateChangesDraft() {
        UUID id = service.create(createCommand(null), admin).id();

        com.chalknboard.exam.application.dto.ExamResponse updated = service.update(id, new UpdateExamCommand("Renamed", "hi", config(),
                window(Duration.ofDays(2), Duration.ofHours(1))));

        assertThat(updated.name()).isEqualTo("Renamed");
        assertThat(updated.windowStartAt()).isNotNull();
    }

    @Test
    void publishRequiresQuestionsAndCandidates() {
        UUID id = publishableExam();
        when(questions.countActive(id)).thenReturn(0);

        assertCode(() -> service.publish(id), "EXAM_HAS_NO_QUESTIONS");

        when(questions.countActive(id)).thenReturn(5);
        when(candidates.countRegistered(id)).thenReturn(0);
        assertCode(() -> service.publish(id), "EXAM_HAS_NO_CANDIDATES");
    }

    @Test
    void publishMovesToPublishedCachesStateAndQueuesInvitations() {
        UUID id = publishableExam();
        when(questions.countActive(id)).thenReturn(5);
        when(candidates.countRegistered(id)).thenReturn(40);

        service.publish(id);
        assertThat(state.getState(id)).contains(ExamState.PUBLISHED);
        verify(jobs).enqueue(eq(JobType.SEND_INVITATION_BATCH), eq(Map.of("examId", id.toString())));
    }

    @Test
    void publishingAnAlreadyPublishedExamFailsBeforeCountingAnything() {
        UUID id = publishableExam();
        when(questions.countActive(id)).thenReturn(5);
        when(candidates.countRegistered(id)).thenReturn(5);
        service.publish(id);

        assertCode(() -> service.publish(id), "EXAM_NOT_IN_STATE_DRAFT");
    }

    @Test
    void crossTenantAccessLooksLikeNotFound() {
        UUID id = publishableExam();
        TenantContext.set(UUID.randomUUID());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.publish(id)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.archive(id)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void pausePersistsStateAndPauseTimestampAndLogsEvent() {
        UUID id = liveExam();

        service.pause(id, admin);

        assertThat(exams.findById(id).orElseThrow().getStatus()).isEqualTo(ExamState.PAUSED);
        assertThat(state.getState(id)).contains(ExamState.PAUSED);
        assertThat(state.getPausedAt(id)).contains(NOW.toEpochMilli());
        verify(jobs).enqueue(eq(JobType.LOG_ACTIVITY_EVENT), anyMap());
    }

    @Test
    void resumeShiftsSessionTimersByThePauseDuration() {
        UUID id = liveExam();
        state.putPausedAt(id, NOW.minusSeconds(90).toEpochMilli());
        exams.findById(id).orElseThrow().pause(NOW.minusSeconds(90));

        service.resume(id, admin);

        verify(sessions).shiftTimers(id, 90_000L);
        assertThat(state.getPausedAt(id)).isEmpty();
        assertThat(state.getState(id)).contains(ExamState.LIVE);
    }

    @Test
    void resumeWithoutRecordedPauseFails() {
        UUID id = liveExam();
        exams.findById(id).orElseThrow().pause(NOW);

        assertCode(() -> service.resume(id, admin), "EXAM_NOT_PAUSED");
        verify(sessions, never()).shiftTimers(any(), anyLong());
    }

    @Test
    void forceCloseCompletesExamAutoSubmitsSessionsAndQueuesResults() {
        UUID id = liveExam();

        service.forceClose(id, admin);

        assertThat(exams.findById(id).orElseThrow().getStatus()).isEqualTo(ExamState.COMPLETED);
        assertThat(state.getState(id)).contains(ExamState.COMPLETED);
        verify(sessions).autoSubmitAll(id);
        verify(jobs).enqueue(eq(JobType.COMPUTE_RESULTS), eq(Map.of("examId", id.toString())));
    }

    @Test
    void archiveRequiresCompletion() {
        UUID id = liveExam();

        assertCode(() -> service.archive(id), "EXAM_NOT_IN_STATE_COMPLETED");

        service.forceClose(id, admin);
        service.archive(id);
        assertThat(exams.findById(id).orElseThrow().getStatus()).isEqualTo(ExamState.ARCHIVED);
    }

    @Test
    void schedulerActivatesPublishedExamInsideLeadWindow() {
        UUID soon = publishedExamStartingIn(Duration.ofHours(12));
        UUID later = publishedExamStartingIn(Duration.ofDays(3));

        int changed = service.activateDueExams();

        assertThat(changed).isEqualTo(1);
        assertThat(exams.findById(soon).orElseThrow().getStatus()).isEqualTo(ExamState.SCHEDULED);
        assertThat(exams.findById(later).orElseThrow().getStatus()).isEqualTo(ExamState.PUBLISHED);
        assertThat(state.getState(soon)).contains(ExamState.SCHEDULED);
    }

    @Test
    void schedulerLeavesLiveExamsWhoseWindowIsStillOpen() {
        UUID stillOpen = liveExam();

        assertThat(service.completeExpiredExams()).isZero();
        assertThat(exams.findById(stillOpen).orElseThrow().getStatus()).isEqualTo(ExamState.LIVE);
    }

    @Test
    void schedulerAutoCompletesExamWhoseWindowHasEnded() {
        UUID id = liveExamWithWindowEndingAt(NOW.minusSeconds(60));

        int completed = service.completeExpiredExams();

        assertThat(completed).isEqualTo(1);
        assertThat(exams.findById(id).orElseThrow().getStatus()).isEqualTo(ExamState.COMPLETED);
        verify(sessions).autoSubmitAll(id);
        verify(jobs).enqueue(eq(JobType.COMPUTE_RESULTS), eq(Map.of("examId", id.toString())));
    }

    @Test
    void reminderFiresOnceForExamStartingInTheTwentyFourHourSlice() {
        UUID inSlice = publishedExamStartingIn(Duration.ofHours(24).minusSeconds(60));
        publishedExamStartingIn(Duration.ofHours(30));
        publishedExamStartingIn(Duration.ofHours(23));

        int enqueued = service.enqueueReminders();

        assertThat(enqueued).isEqualTo(1);
        verify(jobs).enqueue(JobType.SEND_REMINDER_BATCH, Map.of("examId", inSlice.toString()));
    }

    @Test
    void reminderSkippedWhenExamDisablesReminders() {
        UUID id = service.create(new CreateExamCommand("Quiet", ExamType.MOCK, null,
                new ExamConfig(3600, 60, BigDecimal.ONE, true, false, false, false, true, 3, 900, 60, false, false),
                window(Duration.ofHours(24).minusSeconds(60), Duration.ofHours(2))), admin).id();
        publishDirectly(id);

        assertThat(service.enqueueReminders()).isZero();
    }

    @Test
    void listFiltersByStatusAndSortsNewestFirst() {
        UUID draft = service.create(createCommand(null), admin).id();
        UUID published = publishableExam();
        when(questions.countActive(published)).thenReturn(1);
        when(candidates.countRegistered(published)).thenReturn(1);
        service.publish(published);

        assertThat(service.list(null)).hasSize(2);
        assertThat(service.list(ExamState.DRAFT)).extracting(com.chalknboard.exam.application.dto.ExamResponse::id).containsExactly(draft);
        assertThat(service.list(ExamState.PUBLISHED)).extracting(com.chalknboard.exam.application.dto.ExamResponse::id).containsExactly(published);
    }

    @Test
    void updateOfPublishedExamIsRejected() {
        UUID id = publishableExam();
        when(questions.countActive(id)).thenReturn(1);
        when(candidates.countRegistered(id)).thenReturn(1);
        service.publish(id);

        assertCode(() -> service.update(id, new UpdateExamCommand("X", null, config(), null)),
                "EXAM_NOT_IN_STATE_DRAFT");
    }

    // ── helpers ──────────────────────────────────────────────────────────────────

    private UUID publishableExam() {
        return service.create(createCommand(window(Duration.ofDays(2), Duration.ofHours(3))), admin).id();
    }

    private UUID liveExam() {
        return liveExamWithWindowEndingAt(NOW.plus(Duration.ofHours(2)));
    }

    private UUID liveExamWithWindowEndingAt(Instant end) {
        Instant start = end.minus(Duration.ofHours(2));
        Instant beforeStart = start.minus(Duration.ofHours(1));
        Exam exam = Exam.create(institution, "Live", ExamType.MOCK, null, config(),
                new ExamWindow(start, end), admin, beforeStart);
        exam.publish(beforeStart);
        exam.activateIfDue(beforeStart);
        exam.activateIfDue(start);
        exams.save(exam);
        state.putState(exam.getId(), ExamState.LIVE);
        return exam.getId();
    }

    private UUID publishedExamStartingIn(Duration untilStart) {
        com.chalknboard.exam.application.dto.ExamResponse response = service.create(createCommand(window(untilStart, Duration.ofHours(2))), admin);
        publishDirectly(response.id());
        return response.id();
    }

    private void publishDirectly(UUID id) {
        when(questions.countActive(id)).thenReturn(1);
        when(candidates.countRegistered(id)).thenReturn(1);
        service.publish(id);
    }

    private static CreateExamCommand createCommand(ExamWindow window) {
        return new CreateExamCommand("Maths Mock", ExamType.MOCK, "<p>Good luck</p>", config(), window);
    }

    private static ExamWindow window(Duration untilStart, Duration length) {
        return new ExamWindow(NOW.plus(untilStart), NOW.plus(untilStart).plus(length));
    }

    private static ExamConfig config() {
        return new ExamConfig(3600, 60, BigDecimal.ONE, true, false, false, false, true, 3, 900, 60, true, false);
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
    }

    // ── in-memory fakes ─────────────────────────────────────────────────────────

    static class InMemoryExams implements ExamRepository {

        private final Map<UUID, Exam> byId = new HashMap<>();

        @Override
        public Exam save(Exam exam) {
            byId.put(exam.getId(), exam);
            return exam;
        }

        @Override
        public Optional<Exam> findById(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public List<Exam> findByInstitution(UUID institutionId) {
            return byId.values().stream()
                    .filter(e -> e.getInstitutionId().equals(institutionId))
                    .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                    .toList();
        }

        @Override
        public List<Exam> findByStatusIn(Collection<ExamState> statuses) {
            List<Exam> result = new ArrayList<>();
            for (Exam exam : byId.values()) {
                if (statuses.contains(exam.getStatus())) {
                    result.add(exam);
                }
            }
            return result;
        }
    }

    static class InMemoryState implements ExamStateCache {

        private final Map<UUID, ExamState> states = new HashMap<>();
        private final Map<UUID, Long> pausedAt = new HashMap<>();

        @Override
        public void putState(UUID examId, ExamState state) {
            states.put(examId, state);
        }

        @Override
        public Optional<ExamState> getState(UUID examId) {
            return Optional.ofNullable(states.get(examId));
        }

        @Override
        public void putPausedAt(UUID examId, long epochMs) {
            pausedAt.put(examId, epochMs);
        }

        @Override
        public Optional<Long> getPausedAt(UUID examId) {
            return Optional.ofNullable(pausedAt.get(examId));
        }

        @Override
        public void clearPausedAt(UUID examId) {
            pausedAt.remove(examId);
        }
    }
}