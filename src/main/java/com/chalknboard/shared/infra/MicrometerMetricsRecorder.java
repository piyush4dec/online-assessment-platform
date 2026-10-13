package com.chalknboard.shared.infra;

import com.chalknboard.shared.domain.MetricsRecorder;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Micrometer bridge for {@link MetricsRecorder}. Counters are built once; increments are cheap. */
public class MicrometerMetricsRecorder implements MetricsRecorder {

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();
    private final MeterRegistry registry;

    public MicrometerMetricsRecorder(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void examCreated() {
        count("oap.exam.created");
    }

    @Override
    public void examPublished() {
        count("oap.exam.published");
    }

    @Override
    public void examPaused() {
        count("oap.exam.paused");
    }

    @Override
    public void examResumed() {
        count("oap.exam.resumed");
    }

    @Override
    public void examForceClosed() {
        count("oap.exam.force_closed");
    }

    @Override
    public void examArchived() {
        count("oap.exam.archived");
    }

    @Override
    public void sessionStarted() {
        count("oap.session.started");
    }

    @Override
    public void sessionCompleted() {
        count("oap.session.completed");
    }

    @Override
    public void sessionReconnected() {
        count("oap.session.reconnected");
    }

    @Override
    public void answerSubmitted() {
        count("oap.answer.submitted");
    }

    @Override
    public void recoveryApproved() {
        count("oap.recovery.approved");
    }

    @Override
    public void resultsComputed(int sessions) {
        count("oap.results.computed");
        counter("oap.results.sessions").increment(sessions);
    }

    @Override
    public void invitationsSent(int count) {
        counter("oap.notification.invitations_sent").increment(count);
    }

    @Override
    public void loginFailed() {
        count("oap.auth.login_failed");
    }

    @Override
    public void passwordResetRequested() {
        count("oap.auth.password_reset_requested");
    }

    @Override
    public void rateLimitRejected() {
        count("oap.ratelimit.rejected");
    }

    @Override
    public void emailSendFailed() {
        count("oap.email.send_failed");
    }

    @Override
    public void jobEnqueueFailed() {
        count("oap.job.enqueue_failed");
    }

    private void count(String name) {
        counter(name).increment();
    }

    private Counter counter(String name) {
        return counters.computeIfAbsent(name,
                n -> Counter.builder(n).description("Online Assessment Platform business event").register(registry));
    }
}
