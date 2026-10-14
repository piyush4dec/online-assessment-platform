package com.chalknboard.exam.infra;

import com.chalknboard.exam.domain.ports.in.ArchiveExamUseCase;
import com.chalknboard.exam.application.CreateExamCommand;
import com.chalknboard.exam.domain.ports.in.CreateExamUseCase;
import com.chalknboard.exam.application.ExamResponse;
import com.chalknboard.exam.domain.ports.in.ForceCloseExamUseCase;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.exam.domain.ports.in.PauseExamUseCase;
import com.chalknboard.exam.domain.ports.in.PublishExamUseCase;
import com.chalknboard.exam.domain.ports.in.ResumeExamUseCase;
import com.chalknboard.exam.application.UpdateExamCommand;
import com.chalknboard.exam.domain.ports.in.UpdateExamUseCase;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.model.ExamType;
import com.chalknboard.exam.domain.model.ExamWindow;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.RequiresRole;
import org.jspecify.annotations.Nullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/exams")
@RequiresRole(UserRole.INSTITUTION_ADMIN)
public class ExamController {

    record ExamConfigRequest(
            int umbrellaDurationSecs,
            int defaultQuestionSecs,
            @NotNull BigDecimal marksPerCorrect,
            boolean showScoreToCandidate,
            boolean showCorrectAnswers,
            boolean randomizeQuestions,
            boolean randomizeOptions,
            boolean allowRecovery,
            int maxRecoveryAttempts,
            int graceWindowSecs,
            int disconnectTimeoutSecs,
            boolean sendReminder,
            Boolean showAnswerFeedback,
            com.chalknboard.shared.domain.TimerMode timerMode) {

        ExamConfig toDomain() {
            return new ExamConfig(umbrellaDurationSecs, defaultQuestionSecs, marksPerCorrect,
                    showScoreToCandidate, showCorrectAnswers, randomizeQuestions, randomizeOptions,
                    allowRecovery, maxRecoveryAttempts, graceWindowSecs, disconnectTimeoutSecs, sendReminder,
                    Boolean.TRUE.equals(showAnswerFeedback),
                    timerMode != null ? timerMode : com.chalknboard.shared.domain.TimerMode.QUESTION);
        }
    }

    record ExamWindowRequest(@NotNull Instant startAt, @NotNull Instant endAt) {
    }

    record CreateExamRequest(
            @NotBlank String name,
            @NotNull ExamType examType,
            String instructions,
            @NotNull @Valid ExamConfigRequest config,
            @Valid ExamWindowRequest window) {
    }

    record UpdateExamRequest(
            @NotBlank String name,
            String instructions,
            @NotNull @Valid ExamConfigRequest config,
            @Valid ExamWindowRequest window) {
    }

    private final CreateExamUseCase create;
    private final UpdateExamUseCase update;
    private final GetExamUseCase get;
    private final PublishExamUseCase publish;
    private final PauseExamUseCase pause;
    private final ResumeExamUseCase resume;
    private final ForceCloseExamUseCase forceClose;
    private final ArchiveExamUseCase archive;

    public ExamController(CreateExamUseCase create, UpdateExamUseCase update, GetExamUseCase get,
                   PublishExamUseCase publish, PauseExamUseCase pause, ResumeExamUseCase resume,
                   ForceCloseExamUseCase forceClose, ArchiveExamUseCase archive) {
        this.create = create;
        this.update = update;
        this.get = get;
        this.publish = publish;
        this.pause = pause;
        this.resume = resume;
        this.forceClose = forceClose;
        this.archive = archive;
    }

    @GetMapping
    List<ExamResponse> list(@RequestParam(required = false) ExamState status) {
        return get.list(status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ExamResponse create(@AuthenticationPrincipal AuthPrincipal principal,
                        @Valid @RequestBody CreateExamRequest body) {
        return create.create(new CreateExamCommand(body.name(), body.examType(), body.instructions(),
                body.config().toDomain(), toWindow(body.window())), principal.subjectId());
    }

    @GetMapping("/{id}")
    ExamResponse get(@PathVariable UUID id) {
        return get.get(id);
    }

    @PutMapping("/{id}")
    ExamResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateExamRequest body) {
        return update.update(id, new UpdateExamCommand(body.name(), body.instructions(),
                body.config().toDomain(), toWindow(body.window())));
    }

    @PostMapping("/{id}/publish")
    void publish(@PathVariable UUID id) {
        publish.publish(id);
    }

    @PostMapping("/{id}/pause")
    void pause(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        pause.pause(id, principal.subjectId());
    }

    @PostMapping("/{id}/resume")
    void resume(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        resume.resume(id, principal.subjectId());
    }

    @PostMapping("/{id}/force-close")
    void forceClose(@PathVariable UUID id, @AuthenticationPrincipal AuthPrincipal principal) {
        forceClose.forceClose(id, principal.subjectId());
    }

    @PostMapping("/{id}/archive")
    void archive(@PathVariable UUID id) {
        archive.archive(id);
    }

    private static @Nullable ExamWindow toWindow(@Nullable ExamWindowRequest request) {
        return request == null ? null : new ExamWindow(request.startAt(), request.endAt());
    }
}
