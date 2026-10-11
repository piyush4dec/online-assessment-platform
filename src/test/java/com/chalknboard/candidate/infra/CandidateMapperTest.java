package com.chalknboard.candidate.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.candidate.domain.CandidateStatus;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.candidate.domain.InviteToken;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.Email;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CandidateMapperTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();

    @Test
    void toEntityFlattensValueObjectsIntoColumns() {
        ExamCandidate candidate = ExamCandidate.register(
                INSTITUTION, EXAM, "Asha", "Rao", "ASHA@Example.com", "CS-01", "A", NOW);
        candidate.assignToken(InviteToken.of("tok-123"));
        candidate.markInviteSent(NOW.plusSeconds(5));

        CandidateEntity entity = CandidateMapper.toEntity(candidate);

        assertThat(entity.getId()).isEqualTo(candidate.getId());
        assertThat(entity.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(entity.getExamId()).isEqualTo(EXAM);
        assertThat(entity.getFirstName()).isEqualTo("Asha");
        assertThat(entity.getLastName()).isEqualTo("Rao");
        assertThat(entity.getEmail()).isEqualTo("asha@example.com");
        assertThat(entity.getRollNumber()).isEqualTo("CS-01");
        assertThat(entity.getSection()).isEqualTo("A");
        assertThat(entity.getStatus()).isEqualTo(CandidateStatus.REGISTERED);
        assertThat(entity.getInviteToken()).isEqualTo("tok-123");
        assertThat(entity.getInviteSentAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(entity.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void roundTripPreservesEveryField() {
        ExamCandidate original = ExamCandidate.register(
                INSTITUTION, EXAM, "Bilal", "Khan", "bilal@example.com", null, "B", NOW);
        original.remove();

        ExamCandidate mapped = CandidateMapper.toDomain(CandidateMapper.toEntity(original));

        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(mapped.getExamId()).isEqualTo(EXAM);
        assertThat(mapped.getFirstName()).isEqualTo("Bilal");
        assertThat(mapped.getLastName()).isEqualTo("Khan");
        assertThat(mapped.getEmail()).isEqualTo(new Email("bilal@example.com"));
        assertThat(mapped.getRollNumber()).isNull();
        assertThat(mapped.getSection()).isEqualTo("B");
        assertThat(mapped.getStatus()).isEqualTo(CandidateStatus.REMOVED);
        assertThat(mapped.getInviteToken()).isNull();
        assertThat(mapped.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void roundTripPreservesInviteToken() {
        ExamCandidate original = ExamCandidate.register(
                INSTITUTION, EXAM, "Asha", "Rao", "asha@example.com", null, null, NOW);
        original.assignToken(InviteToken.of("tok-xyz"));

        ExamCandidate mapped = CandidateMapper.toDomain(CandidateMapper.toEntity(original));

        assertThat(mapped.getInviteToken()).isEqualTo(new InviteToken("tok-xyz"));
    }

    @Test
    void toDomainRebuildsAggregateFromPersistedState() {
        UUID id = UUID.randomUUID();
        CandidateEntity entity = new CandidateEntity(id, INSTITUTION, EXAM, "Asha", "Rao",
                "asha@example.com", "CS-01", "A", CandidateStatus.REGISTERED, null, null, NOW);

        ExamCandidate candidate = CandidateMapper.toDomain(entity);

        assertThat(candidate.getId()).isEqualTo(id);
        assertThat(candidate.getEmail()).isEqualTo(new Email("asha@example.com"));
        assertThat(candidate.isRemoved()).isFalse();
    }

    @Test
    void toDomainRejectsCorruptEmailRatherThanTrustingTheDatabase() {
        CandidateEntity corrupt = new CandidateEntity(UUID.randomUUID(), INSTITUTION, EXAM,
                "Asha", "Rao", "not-an-email", null, null, CandidateStatus.REGISTERED, null, null, NOW);

        assertThatThrownBy(() -> CandidateMapper.toDomain(corrupt))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_EMAIL_FORMAT"));
    }
}
