package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chalknboard.candidate.application.CandidateRosterUseCase;
import com.chalknboard.candidate.application.CandidateRosterView;
import com.chalknboard.result.domain.ReportCandidatePort.CandidateIdentity;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReportCandidateAclAdapterTest {

    private final CandidateRosterUseCase roster = mock(CandidateRosterUseCase.class);
    private final ReportCandidateAclAdapter adapter = new ReportCandidateAclAdapter(roster);

    @Test
    void mapsRosterViewsByIdentity() {
        UUID exam = UUID.randomUUID();
        UUID candidate = UUID.randomUUID();
        when(roster.roster(exam)).thenReturn(List.of(
                new CandidateRosterView(candidate, "Asha Rao", "R-1", "asha@example.com")));

        Map<UUID, CandidateIdentity> identities = adapter.identities(exam);

        assertThat(identities).containsOnlyKeys(candidate);
        CandidateIdentity identity = identities.get(candidate);
        assertThat(identity.fullName()).isEqualTo("Asha Rao");
        assertThat(identity.rollNumber()).isEqualTo("R-1");
    }
}
