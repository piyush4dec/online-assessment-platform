package com.chalknboard.notification.application;

import java.util.UUID;

/** Use cases driven by the notification job handlers. */
public interface SendNotificationUseCase {

    /** Invites every candidate on the exam who has not been invited yet (per-candidate idempotency). */
    void sendInvitationBatch(UUID examId);

    /** Reminds every registered candidate that the exam is about to start. */
    void sendReminderBatch(UUID examId);

    /** Sends an approved recovery link. */
    void sendRecoveryEmail(String to, String candidateName, UUID examId, String rawToken);

    /** Sends a password-reset link. */
    void sendPasswordReset(String to, String rawToken);
}
