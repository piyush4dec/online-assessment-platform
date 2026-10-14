package com.chalknboard.session.infra;

import com.chalknboard.session.application.ApproveRecoveryUseCase;
import com.chalknboard.session.application.AutoSubmitUseCase;
import com.chalknboard.session.application.GetSessionStatusUseCase;
import com.chalknboard.session.application.ReconnectUseCase;
import com.chalknboard.session.application.SessionStatusResponse;
import com.chalknboard.session.application.StartExamCommand;
import com.chalknboard.session.application.StartExamUseCase;
import com.chalknboard.session.application.StartSessionResponse;
import com.chalknboard.session.application.SubmitAnswerCommand;
import com.chalknboard.session.application.SubmitAnswerResponse;
import com.chalknboard.session.application.SubmitAnswerUseCase;
import com.chalknboard.session.application.NavigateQuestionResponse;
import com.chalknboard.session.application.NavigateQuestionUseCase;
import com.chalknboard.session.application.VerifySessionCommand;
import com.chalknboard.session.application.VerifySessionResponse;
import com.chalknboard.session.application.VerifySessionUseCase;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.RequiresRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The exam runner surface. {@code /verify} and {@code /start} are unauthenticated (the invite token
 * plus typed email are the proof); everything else needs the exam token minted at start.
 */
@RestController
@RequestMapping("/api/v1/sessions")
class SessionController {

    private final VerifySessionUseCase verify;
    private final StartExamUseCase start;
    private final SubmitAnswerUseCase submit;
    private final AutoSubmitUseCase autoSubmit;
    private final ReconnectUseCase reconnect;
    private final GetSessionStatusUseCase status;
    private final ApproveRecoveryUseCase approveRecovery;
    private final NavigateQuestionUseCase navigate;

    SessionController(VerifySessionUseCase verify, StartExamUseCase start, SubmitAnswerUseCase submit,
                      AutoSubmitUseCase autoSubmit, ReconnectUseCase reconnect, GetSessionStatusUseCase status,
                      ApproveRecoveryUseCase approveRecovery, NavigateQuestionUseCase navigate) {
        this.verify = verify;
        this.start = start;
        this.submit = submit;
        this.autoSubmit = autoSubmit;
        this.reconnect = reconnect;
        this.status = status;
        this.approveRecovery = approveRecovery;
        this.navigate = navigate;
    }

    record CredentialsRequest(@NotBlank String inviteToken, @NotBlank String email, @NotNull UUID examId) {
    }

    record SubmitAnswerRequest(@NotNull UUID questionId, List<String> selectedOptions, Integer timeTakenMs) {
    }

    @PostMapping("/verify")
    VerifySessionResponse verify(@Valid @RequestBody CredentialsRequest body) {
        return verify.verify(new VerifySessionCommand(body.inviteToken(), body.email(), body.examId()));
    }

    @PostMapping("/start")
    StartSessionResponse start(@Valid @RequestBody CredentialsRequest body, HttpServletRequest request) {
        try {
            return start.start(new StartExamCommand(body.inviteToken(), body.email(), body.examId(),
                    request.getRemoteAddr(), request.getHeader("User-Agent")));
        } catch (DataIntegrityViolationException duplicate) {
            // Simultaneous double-start slipped past the service pre-check: the
            // UNIQUE(exam_id, candidate_id) backstop fired. Same answer as the check.
            throw new BusinessRuleException("SESSION_ALREADY_STARTED",
                    "This candidate has already started this exam; reconnect to continue");
        }
    }

    @PostMapping("/{sessionId}/answers")
    @RequiresRole(UserRole.CANDIDATE)
    SubmitAnswerResponse submit(@PathVariable UUID sessionId, @Valid @RequestBody SubmitAnswerRequest body,
                                @AuthenticationPrincipal AuthPrincipal principal) {
        int timeTakenMs = body.timeTakenMs() == null ? 0 : body.timeTakenMs();
        return submit.submit(sessionId,
                new SubmitAnswerCommand(body.questionId(), body.selectedOptions(), timeTakenMs), principal);
    }

    @PostMapping("/{sessionId}/auto-submit")
    @RequiresRole(UserRole.CANDIDATE)
    void autoSubmit(@PathVariable UUID sessionId, @AuthenticationPrincipal AuthPrincipal principal) {
        autoSubmit.autoSubmit(sessionId, principal);
    }

    @GetMapping("/{sessionId}/status")
    @RequiresRole(UserRole.CANDIDATE)
    SessionStatusResponse status(@PathVariable UUID sessionId, @AuthenticationPrincipal AuthPrincipal principal) {
        return status.status(sessionId, principal);
    }

    @PostMapping("/{sessionId}/reconnect")
    @RequiresRole(UserRole.CANDIDATE)
    StartSessionResponse reconnect(@PathVariable UUID sessionId, @AuthenticationPrincipal AuthPrincipal principal) {
        return reconnect.reconnect(sessionId, principal);
    }

    @PostMapping("/{sessionId}/approve-recovery")
    @RequiresRole(UserRole.INSTITUTION_ADMIN)
    void approveRecovery(@PathVariable UUID sessionId, @AuthenticationPrincipal AuthPrincipal principal) {
        approveRecovery.approve(sessionId, principal.subjectId());
    }

    @GetMapping("/{sessionId}/question/{index}")
    @RequiresRole(UserRole.CANDIDATE)
    NavigateQuestionResponse navigate(@PathVariable UUID sessionId, @PathVariable int index,
                                      @AuthenticationPrincipal AuthPrincipal principal) {
        return navigate.navigate(sessionId, index, principal);
    }
}
