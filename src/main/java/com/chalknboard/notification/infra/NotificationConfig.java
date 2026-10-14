package com.chalknboard.notification.infra;

import com.chalknboard.candidate.application.CandidateNotificationUseCase;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.notification.application.SendNotificationUseCase;
import com.chalknboard.notification.domain.CandidateNotifyPort;
import com.chalknboard.notification.domain.EmailGateway;
import com.chalknboard.notification.domain.ExamDetailsPort;
import com.chalknboard.shared.application.JobHandler;
import com.chalknboard.shared.domain.JobQueue.JobType;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/** Composition root for the notification context: gateway wiring plus one job handler per job type. */
@Configuration
class NotificationConfig {

    @Bean
    EmailGateway emailGateway(ObjectProvider<JavaMailSender> mailSender,
                              @org.springframework.beans.factory.annotation.Value("${chalknboard.exam-base-url:http://localhost:3000}") String examBaseUrl,
                              @org.springframework.beans.factory.annotation.Value("${chalknboard.admin-base-url:http://localhost:3000}") String adminBaseUrl) {
        JavaMailSender sender = mailSender.getIfAvailable();
        return sender != null
                ? new SmtpEmailAdapter(sender, examBaseUrl, adminBaseUrl)
                : new LoggingEmailGateway();
    }

    @Bean
    CandidateNotifyPort candidateNotifyPort(CandidateNotificationUseCase candidates) {
        return new CandidateNotifyAdapter(candidates);
    }

    @Bean
    ExamDetailsPort examDetailsPort(ExamQueryPort exams) {
        return new ExamDetailsAdapter(exams);
    }

    @Bean
    JobHandler sendInvitationBatchHandler(SendNotificationUseCase notifications) {
        return handler(JobType.SEND_INVITATION_BATCH,
                payload -> notifications.sendInvitationBatch(UUID.fromString(payload.get("examId"))));
    }

    @Bean
    JobHandler sendReminderBatchHandler(SendNotificationUseCase notifications) {
        return handler(JobType.SEND_REMINDER_BATCH,
                payload -> notifications.sendReminderBatch(UUID.fromString(payload.get("examId"))));
    }

    @Bean
    JobHandler sendRecoveryEmailHandler(SendNotificationUseCase notifications) {
        return handler(JobType.SEND_RECOVERY_EMAIL, payload -> {
            String email = payload.get("email");
            if (email != null && !email.isBlank()) {
                notifications.sendRecoveryEmail(email, payload.getOrDefault("candidateName", ""),
                        UUID.fromString(payload.get("examId")), payload.get("rawToken"));
            }
        });
    }

    @Bean
    JobHandler sendPasswordResetHandler(SendNotificationUseCase notifications) {
        return handler(JobType.SEND_PASSWORD_RESET,
                payload -> notifications.sendPasswordReset(payload.get("email"), payload.get("rawToken")));
    }

    private static JobHandler handler(JobType type, Consumer<Map<String, String>> action) {
        return new JobHandler() {
            @Override
            public JobType jobType() {
                return type;
            }

            @Override
            public void handle(Map<String, String> payload) {
                action.accept(payload);
            }
        };
    }
}
