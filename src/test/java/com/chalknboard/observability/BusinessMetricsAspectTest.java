package com.chalknboard.observability;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.session.application.SubmitAnswerResponse;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.MetricsRecorder;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Calls the advice methods directly (they are plain methods on a Spring bean). Proxy weaving
 * itself is Spring's job and is covered by the smoke test + Prometheus counters.
 */
class BusinessMetricsAspectTest {

    private final List<String> events = new ArrayList<>();
    private final RecordingRecorder recorder = new RecordingRecorder();
    private final BusinessMetricsAspect aspect = new BusinessMetricsAspect(recorder);

    @Test
    void examLifecycleAdviceRecordsEachEvent() {
        aspect.examCreated();
        aspect.examPublished();
        aspect.examPaused();
        aspect.examResumed();
        aspect.examForceClosed();
        aspect.examArchived();

        assertThat(events).containsExactly("examCreated", "examPublished", "examPaused",
                "examResumed", "examForceClosed", "examArchived");
    }

    @Test
    void finalSubmitCountsCompletionOtherwiseAnswer() {
        aspect.answerSubmitted(new SubmitAnswerResponse(null, 1000L, true));
        aspect.answerSubmitted(new SubmitAnswerResponse(null, 1000L, false));

        assertThat(events).containsExactly("sessionCompleted", "answerSubmitted");
    }

    @Test
    void sessionAndRecoveryAdviceRecords() {
        aspect.sessionStarted();
        aspect.sessionReconnected();
        aspect.recoveryApproved();

        assertThat(events).containsExactly("sessionStarted", "sessionReconnected", "recoveryApproved");
    }

    @Test
    void onlyInvalidCredentialsCountsAsLoginFailure() {
        aspect.loginFailed(new BusinessRuleException("INVALID_CREDENTIALS", "Invalid email or password"));
        aspect.loginFailed(new BusinessRuleException("USER_INACTIVE", "User is inactive"));

        assertThat(events).containsExactly("loginFailed");
    }

    @Test
    void resultsAndInvitationCountsCarryAmounts() {
        aspect.resultsComputed(3);
        aspect.invitationSent();
        aspect.emailSendFailed(new RuntimeException("smtp down"));
        aspect.jobEnqueueFailed(new RuntimeException("redis down"));

        assertThat(events).containsExactly("resultsComputed:3", "invitationsSent:1",
                "emailSendFailed", "jobEnqueueFailed");
    }

    private class RecordingRecorder implements MetricsRecorder {
        @Override
        public void examCreated() {
            events.add("examCreated");
        }

        @Override
        public void examPublished() {
            events.add("examPublished");
        }

        @Override
        public void examPaused() {
            events.add("examPaused");
        }

        @Override
        public void examResumed() {
            events.add("examResumed");
        }

        @Override
        public void examForceClosed() {
            events.add("examForceClosed");
        }

        @Override
        public void examArchived() {
            events.add("examArchived");
        }

        @Override
        public void sessionStarted() {
            events.add("sessionStarted");
        }

        @Override
        public void sessionCompleted() {
            events.add("sessionCompleted");
        }

        @Override
        public void sessionReconnected() {
            events.add("sessionReconnected");
        }

        @Override
        public void answerSubmitted() {
            events.add("answerSubmitted");
        }

        @Override
        public void recoveryApproved() {
            events.add("recoveryApproved");
        }

        @Override
        public void resultsComputed(int sessions) {
            events.add("resultsComputed:" + sessions);
        }

        @Override
        public void invitationsSent(int count) {
            events.add("invitationsSent:" + count);
        }

        @Override
        public void loginFailed() {
            events.add("loginFailed");
        }

        @Override
        public void emailSendFailed() {
            events.add("emailSendFailed");
        }

        @Override
        public void jobEnqueueFailed() {
            events.add("jobEnqueueFailed");
        }
    }
}
