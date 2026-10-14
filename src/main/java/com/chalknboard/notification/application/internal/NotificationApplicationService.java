package com.chalknboard.notification.application.internal;

import com.chalknboard.notification.application.SendNotificationUseCase;
import com.chalknboard.notification.domain.CandidateNotifyPort;
import com.chalknboard.notification.domain.CandidateNotifyPort.Invitee;
import com.chalknboard.notification.domain.EmailGateway;
import com.chalknboard.notification.domain.EmailJob;
import com.chalknboard.notification.domain.EmailType;
import com.chalknboard.notification.domain.ExamDetailsPort;
import com.chalknboard.notification.domain.ExamDetailsPort.ExamDetails;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the {@link EmailJob}s for each notification use case and delegates delivery to the gateway.
 * Recipients and exam metadata arrive through ACL ports, so this class knows nothing about the
 * candidate or exam domains.
 */
@Service
@Transactional
public class NotificationApplicationService implements SendNotificationUseCase {

    private final EmailGateway emailGateway;
    private final CandidateNotifyPort candidates;
    private final ExamDetailsPort exams;

    private static final Logger log = LoggerFactory.getLogger(NotificationApplicationService.class);

    public NotificationApplicationService(EmailGateway emailGateway, CandidateNotifyPort candidates,
                                          ExamDetailsPort exams) {
        this.emailGateway = Objects.requireNonNull(emailGateway);
        this.candidates = Objects.requireNonNull(candidates);
        this.exams = Objects.requireNonNull(exams);
    }

    @Override
    public void sendInvitationBatch(UUID examId) {
        ExamDetails exam = exams.details(examId);
        int sent = 0;
        for (Invitee invitee : candidates.pendingInvitations(examId)) {
            Map<String, Object> variables = base(exam, invitee);
            variables.put("inviteToken", invitee.inviteToken());
            emailGateway.send(new EmailJob(invitee.email(),
                    "You're invited: " + exam.name(), EmailType.INVITATION, variables));
            candidates.markInviteSent(invitee.candidateId());
            sent++;
        }
        log.info("Invitation batch sent examId={} emails={}", examId, sent);
    }

    @Override
    public void sendReminderBatch(UUID examId) {
        ExamDetails exam = exams.details(examId);
        for (Invitee invitee : candidates.registeredCandidates(examId)) {
            emailGateway.send(new EmailJob(invitee.email(),
                    "Reminder: " + exam.name() + " starts soon", EmailType.REMINDER, base(exam, invitee)));
        }
    }

    @Override
    public void sendRecoveryEmail(String to, String candidateName, UUID examId, @Nullable String rawToken) {
        ExamDetails exam = exams.details(examId);
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("candidateName", candidateName);
        variables.put("examName", exam.name());
        variables.put("recoveryToken", rawToken);
        emailGateway.send(new EmailJob(to, "Recovery link for " + exam.name(), EmailType.RECOVERY, variables));
    }

    @Override
    public void sendPasswordReset(@Nullable String to, @Nullable String rawToken) {
        if (to == null || rawToken == null) {
            log.warn("sendPasswordReset called with null to or rawToken; skipping");
            return;
        }
        emailGateway.send(new EmailJob(to, "Reset your ChalkNBoard password", EmailType.PASSWORD_RESET,
                Map.of("resetToken", rawToken)));
    }

    private static Map<String, Object> base(ExamDetails exam, Invitee invitee) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("candidateName", invitee.fullName());
        variables.put("examName", exam.name());
        variables.put("windowStartAt", exam.windowStartAt() == null ? "" : exam.windowStartAt().toString());
        variables.put("windowEndAt", exam.windowEndAt() == null ? "" : exam.windowEndAt().toString());
        return variables;
    }
}
