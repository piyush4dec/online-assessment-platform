package com.chalknboard.notification.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chalknboard.candidate.application.CandidateContactView;
import com.chalknboard.candidate.application.CandidateNotificationUseCase;
import com.chalknboard.notification.domain.CandidateNotifyPort.Invitee;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CandidateNotifyAdapterTest {

    private final CandidateNotificationUseCase source = mock(CandidateNotificationUseCase.class);
    private final CandidateNotifyAdapter adapter = new CandidateNotifyAdapter(source);

    @Test
    void pendingInvitationsMapsTheCandidateView() {
        UUID candidate = UUID.randomUUID();
        UUID exam = UUID.randomUUID();
        when(source.pendingInvitations(exam)).thenReturn(List.of(
                new CandidateContactView(candidate, "asha@example.com", "Asha Rao", "tok-1")));

        List<Invitee> invitees = adapter.pendingInvitations(exam);

        assertThat(invitees).hasSize(1);
        assertThat(invitees.get(0).candidateId()).isEqualTo(candidate);
        assertThat(invitees.get(0).email()).isEqualTo("asha@example.com");
        assertThat(invitees.get(0).fullName()).isEqualTo("Asha Rao");
        assertThat(invitees.get(0).inviteToken()).isEqualTo("tok-1");
    }

    @Test
    void markInviteSentIsDelegated() {
        UUID candidate = UUID.randomUUID();

        adapter.markInviteSent(candidate);

        org.mockito.Mockito.verify(source).markInviteSent(candidate);
    }
}
