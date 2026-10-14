package com.chalknboard.notification.application;

import com.chalknboard.notification.application.internal.NotificationApplicationService;
import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.notification.domain.CandidateNotifyPort;
import com.chalknboard.notification.domain.EmailGateway;
import com.chalknboard.notification.domain.EmailJob;
import com.chalknboard.notification.domain.EmailType;
import com.chalknboard.notification.domain.ExamDetailsPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotificationApplicationServiceTest {

    private final UUID exam = UUID.randomUUID();
    private final UUID candidate = UUID.randomUUID();

    private final RecordingGateway gateway = new RecordingGateway();
    private final FakeCandidates candidates = new FakeCandidates();
    private final FakeExams exams = new FakeExams();
    private final NotificationApplicationService service =
            new NotificationApplicationService(gateway, candidates, exams);

    @BeforeEach
    void setUp() {
        exams.details = new ExamDetailsPort.ExamDetails(exam, "Midterm",
                Instant.parse("2026-10-12T09:00:00Z"), Instant.parse("2026-10-12T11:00:00Z"));
    }

    @Test
    void invitationBatchSendsThenMarksEachCandidateSent() {
        candidates.pending = List.of(new CandidateNotifyPort.Invitee(
                candidate, "asha@example.com", "Asha Rao", "tok-1"));

        service.sendInvitationBatch(exam);

        assertThat(gateway.jobs).hasSize(1);
        EmailJob job = gateway.jobs.get(0);
        assertThat(job.to()).isEqualTo("asha@example.com");
        assertThat(job.type()).isEqualTo(EmailType.INVITATION);
        assertThat(job.subject()).contains("Midterm");
        assertThat(job.variables()).containsEntry("inviteToken", "tok-1")
                .containsEntry("candidateName", "Asha Rao")
                .containsEntry("examName", "Midterm");
        assertThat(candidates.marked).containsExactly(candidate);
    }

    @Test
    void invitationBatchDoesNothingWhenNobodyIsPending() {
        service.sendInvitationBatch(exam);

        assertThat(gateway.jobs).isEmpty();
        assertThat(candidates.marked).isEmpty();
    }

    @Test
    void reminderBatchTargetsRegisteredCandidatesWithoutTokens() {
        candidates.registered = List.of(new CandidateNotifyPort.Invitee(
                candidate, "asha@example.com", "Asha Rao", null));

        service.sendReminderBatch(exam);

        assertThat(gateway.jobs).hasSize(1);
        assertThat(gateway.jobs.get(0).type()).isEqualTo(EmailType.REMINDER);
        assertThat(gateway.jobs.get(0).subject()).contains("Reminder").contains("Midterm");
        assertThat(candidates.marked).isEmpty();
    }

    @Test
    void recoveryEmailCarriesTheRawTokenAndRecipient() {
        service.sendRecoveryEmail("asha@example.com", "Asha Rao", exam, "raw-1");

        EmailJob job = gateway.jobs.get(0);
        assertThat(job.type()).isEqualTo(EmailType.RECOVERY);
        assertThat(job.to()).isEqualTo("asha@example.com");
        assertThat(job.variables()).containsEntry("recoveryToken", "raw-1")
                .containsEntry("candidateName", "Asha Rao")
                .containsEntry("examName", "Midterm");
    }

    @Test
    void passwordResetCarriesTheRawToken() {
        service.sendPasswordReset("user@example.com", "raw-2");

        EmailJob job = gateway.jobs.get(0);
        assertThat(job.type()).isEqualTo(EmailType.PASSWORD_RESET);
        assertThat(job.to()).isEqualTo("user@example.com");
        assertThat(job.variables()).containsEntry("resetToken", "raw-2");
    }

    static class RecordingGateway implements EmailGateway {

        final List<EmailJob> jobs = new ArrayList<>();

        @Override
        public void send(EmailJob job) {
            jobs.add(job);
        }
    }

    static class FakeCandidates implements CandidateNotifyPort {

        List<Invitee> pending = List.of();
        List<Invitee> registered = List.of();
        final List<UUID> marked = new ArrayList<>();

        @Override
        public List<Invitee> pendingInvitations(UUID examId) {
            return pending;
        }

        @Override
        public List<Invitee> registeredCandidates(UUID examId) {
            return registered;
        }

        @Override
        public void markInviteSent(UUID candidateId) {
            marked.add(candidateId);
        }
    }

    static class FakeExams implements ExamDetailsPort {

        ExamDetails details;

        @Override
        public ExamDetails details(UUID examId) {
            return details;
        }
    }
}
