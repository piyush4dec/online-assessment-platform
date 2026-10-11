package com.chalknboard.notification.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.chalknboard.notification.application.SendNotificationUseCase;
import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationConfigTest {

    private final NotificationConfig config = new NotificationConfig();
    private final SendNotificationUseCase notifications = mock(SendNotificationUseCase.class);
    private final UUID exam = UUID.randomUUID();

    @Test
    void invitationAndReminderHandlersDispatchByExamId() {
        JobHandler invitation = config.sendInvitationBatchHandler(notifications);
        JobHandler reminder = config.sendReminderBatchHandler(notifications);

        assertThat(invitation.jobType()).isEqualTo(JobType.SEND_INVITATION_BATCH);
        assertThat(reminder.jobType()).isEqualTo(JobType.SEND_REMINDER_BATCH);

        invitation.handle(Map.of("examId", exam.toString()));
        reminder.handle(Map.of("examId", exam.toString()));

        verify(notifications).sendInvitationBatch(exam);
        verify(notifications).sendReminderBatch(exam);
    }

    @Test
    void recoveryHandlerDispatchesWhenARecipientIsPresent() {
        JobHandler handler = config.sendRecoveryEmailHandler(notifications);
        assertThat(handler.jobType()).isEqualTo(JobType.SEND_RECOVERY_EMAIL);

        handler.handle(Map.of("examId", exam.toString(), "email", "asha@example.com",
                "candidateName", "Asha Rao", "rawToken", "raw-1"));

        verify(notifications).sendRecoveryEmail("asha@example.com", "Asha Rao", exam, "raw-1");
    }

    @Test
    void recoveryHandlerSkipsWhenTheCandidateHasNoEmail() {
        config.sendRecoveryEmailHandler(notifications).handle(Map.of("examId", exam.toString()));

        verifyNoInteractions(notifications);
    }

    @Test
    void passwordResetHandlerDispatchesByEmail() {
        JobHandler handler = config.sendPasswordResetHandler(notifications);
        assertThat(handler.jobType()).isEqualTo(JobType.SEND_PASSWORD_RESET);

        handler.handle(Map.of("email", "user@example.com", "rawToken", "raw-2"));

        verify(notifications).sendPasswordReset("user@example.com", "raw-2");
    }
}
