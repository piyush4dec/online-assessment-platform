package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chalknboard.candidate.application.CandidateContactView;
import com.chalknboard.candidate.application.CandidateNotificationUseCase;
import com.chalknboard.candidate.domain.CandidateVerificationPort;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.session.domain.CandidateContact;
import com.chalknboard.session.domain.VerifiedCandidate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CandidateAclAdapterTest {

    private final CandidateVerificationPort port = mock(CandidateVerificationPort.class);
    private final CandidateNotificationUseCase contacts = mock(CandidateNotificationUseCase.class);
    private final CandidateAclAdapter adapter = new CandidateAclAdapter(port, contacts);

    @Test
    void mapsTheCandidateAggregateToTheSessionLocalType() {
        UUID candidateId = UUID.randomUUID();
        UUID institution = UUID.randomUUID();
        UUID exam = UUID.randomUUID();
        ExamCandidate candidate = mock(ExamCandidate.class);
        when(candidate.getId()).thenReturn(candidateId);
        when(candidate.getInstitutionId()).thenReturn(institution);
        when(candidate.getExamId()).thenReturn(exam);
        when(port.verifyAndGet("tok", "a@b.com", exam)).thenReturn(candidate);

        VerifiedCandidate verified = adapter.verifyAndGet("tok", "a@b.com", exam);

        assertThat(verified.candidateId()).isEqualTo(candidateId);
        assertThat(verified.institutionId()).isEqualTo(institution);
        assertThat(verified.examId()).isEqualTo(exam);
    }

    @Test
    void mapsContactDetails() {
        UUID candidateId = UUID.randomUUID();
        when(contacts.contactOf(candidateId))
                .thenReturn(Optional.of(new CandidateContactView(candidateId, "asha@example.com", "Asha Rao", null)));

        CandidateContact contact = adapter.contactOf(candidateId).orElseThrow();

        assertThat(contact.candidateId()).isEqualTo(candidateId);
        assertThat(contact.email()).isEqualTo("asha@example.com");
        assertThat(contact.fullName()).isEqualTo("Asha Rao");
    }

    @Test
    void contactIsEmptyWhenTheCandidateIsUnknown() {
        when(contacts.contactOf(UUID.randomUUID())).thenReturn(Optional.empty());

        assertThat(adapter.contactOf(UUID.randomUUID())).isEmpty();
    }
}
