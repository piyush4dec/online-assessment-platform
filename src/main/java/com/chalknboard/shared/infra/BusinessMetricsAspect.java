package com.chalknboard.shared.infra;

import com.chalknboard.session.application.SubmitAnswerResponse;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.MetricsRecorder;
import java.util.Objects;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * Records business-event counters without touching the services: every advice below observes a
 * public method on a Spring bean from the outside. Application and domain code stay free of
 * metrics calls; the counting engine is {@link MetricsRecorder}.
 *
 * <p>Deliberate exceptions: {@link RateLimitFilter} keeps a direct {@link MetricsRecorder} call
 * because it is instantiated with {@code new} (not a bean) and its rejection path is private —
 * Spring AOP can advise neither. If a pointcut below ever stops matching (e.g. after a rename),
 * it fails silent, so keep the method names here in sync with the services.
 */
@Aspect
@Component
public class BusinessMetricsAspect {

    private final MetricsRecorder metrics;

    public BusinessMetricsAspect(MetricsRecorder metrics) {
        this.metrics = Objects.requireNonNull(metrics);
    }

    // ── Exam lifecycle ───────────────────────────────────────────

    @AfterReturning("execution(* com.chalknboard.exam.application.usecase.ExamApplicationService.create(..))")
    public void examCreated() {
        metrics.examCreated();
    }

    @AfterReturning("execution(* com.chalknboard.exam.application.usecase.ExamApplicationService.publish(..))")
    public void examPublished() {
        metrics.examPublished();
    }

    @AfterReturning("execution(* com.chalknboard.exam.application.usecase.ExamApplicationService.pause(..))")
    public void examPaused() {
        metrics.examPaused();
    }

    @AfterReturning("execution(* com.chalknboard.exam.application.usecase.ExamApplicationService.resume(..))")
    public void examResumed() {
        metrics.examResumed();
    }

    @AfterReturning("execution(* com.chalknboard.exam.application.usecase.ExamApplicationService.forceClose(..))")
    public void examForceClosed() {
        metrics.examForceClosed();
    }

    @AfterReturning("execution(* com.chalknboard.exam.application.usecase.ExamApplicationService.archive(..))")
    public void examArchived() {
        metrics.examArchived();
    }

    // ── Candidate sessions ───────────────────────────────────────

    @AfterReturning("execution(* com.chalknboard.session.application.SessionApplicationService.start(..))")
    public void sessionStarted() {
        metrics.sessionStarted();
    }

    @AfterReturning(
            pointcut = "execution(* com.chalknboard.session.application.SessionApplicationService.submit(..))",
            returning = "response")
    public void answerSubmitted(SubmitAnswerResponse response) {
        if (response.submitted()) {
            metrics.sessionCompleted();
        } else {
            metrics.answerSubmitted();
        }
    }

    @AfterReturning("execution(* com.chalknboard.session.application.SessionApplicationService.reconnect(..))")
    public void sessionReconnected() {
        metrics.sessionReconnected();
    }

    @AfterReturning("execution(* com.chalknboard.session.application.SessionApplicationService.approve(..))")
    public void recoveryApproved() {
        metrics.recoveryApproved();
    }

    // ── Auth ─────────────────────────────────────────────────────

    @AfterThrowing(
            pointcut = "execution(* com.chalknboard.auth.application.AuthApplicationService.login(..))",
            throwing = "ex")
    public void loginFailed(BusinessRuleException ex) {
        if ("INVALID_CREDENTIALS".equals(ex.code())) {
            metrics.loginFailed();
        }
    }

    @AfterReturning("execution(* com.chalknboard.auth.application.AuthApplicationService.request(..))")
    public void passwordResetRequested() {
        metrics.passwordResetRequested();
    }

    // ── Results (compute returns the scored-session count) ───────

    @AfterReturning(
            pointcut = "execution(* com.chalknboard.result.application.ResultApplicationService.compute(..))",
            returning = "sessions")
    public void resultsComputed(int sessions) {
        metrics.resultsComputed(sessions);
    }

    // ── Notifications (counted at delivery edges, not the loop) ──

    @AfterReturning("execution(* com.chalknboard.notification.infra.CandidateNotifyAdapter.markInviteSent(..))")
    public void invitationSent() {
        metrics.invitationsSent(1);
    }

    @AfterThrowing(
            pointcut = "execution(* com.chalknboard.notification.infra.SmtpEmailAdapter.send(..))",
            throwing = "ex")
    public void emailSendFailed(RuntimeException ex) {
        metrics.emailSendFailed();
    }

    @AfterThrowing(
            pointcut = "execution(* com.chalknboard.shared.infra.RedisJobQueue.enqueue(..))",
            throwing = "ex")
    public void jobEnqueueFailed(RuntimeException ex) {
        metrics.jobEnqueueFailed();
    }
}
