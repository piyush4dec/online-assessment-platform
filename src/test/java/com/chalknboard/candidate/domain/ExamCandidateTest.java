package com.chalknboard.candidate.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.Email;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExamCandidateTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();

    @Test
    void registerNormalisesFieldsAndStartsRegistered() {
        ExamCandidate candidate = ExamCandidate.register(
                INSTITUTION, EXAM, "  Asha ", "Rao", " ASHA@Example.COM ", " CS-01 ", " A ", NOW);

        assertThat(candidate.getId()).isNotNull();
        assertThat(candidate.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(candidate.getExamId()).isEqualTo(EXAM);
        assertThat(candidate.getFirstName()).isEqualTo("Asha");
        assertThat(candidate.getLastName()).isEqualTo("Rao");
        assertThat(candidate.getEmail()).isEqualTo(new Email("asha@example.com"));
        assertThat(candidate.getRollNumber()).isEqualTo("CS-01");
        assertThat(candidate.getSection()).isEqualTo("A");
        assertThat(candidate.getStatus()).isEqualTo(CandidateStatus.REGISTERED);
        assertThat(candidate.getInviteToken()).isNull();
        assertThat(candidate.hasBeenInvited()).isFalse();
        assertThat(candidate.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void registerBlanksOptionalFieldsToNull() {
        ExamCandidate candidate = ExamCandidate.register(
                INSTITUTION, EXAM, "Asha", "Rao", "asha@example.com", "  ", null, NOW);

        assertThat(candidate.getRollNumber()).isNull();
        assertThat(candidate.getSection()).isNull();
    }

    @Test
    void registerRejectsBlankName() {
        assertThatThrownBy(() -> ExamCandidate.register(INSTITUTION, EXAM, "Asha", "  ", "a@b.com", null, null, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("NAME_REQUIRED"));
    }

    @Test
    void assignTokenThenIdentitySucceeds() {
        ExamCandidate candidate = registered();
        candidate.assignToken(InviteToken.of("tok-123"));

        candidate.assertIdentity("Asha@Example.com");

        assertThat(candidate.getInviteToken()).isEqualTo(new InviteToken("tok-123"));
    }

    @Test
    void identityMismatchIsRejected() {
        ExamCandidate candidate = registered();

        assertThatThrownBy(() -> candidate.assertIdentity("someone@else.com"))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("EMAIL_MISMATCH"));
    }

    @Test
    void removedCandidateCannotStart() {
        ExamCandidate candidate = registered();
        candidate.remove();

        assertThat(candidate.isRemoved()).isTrue();
        assertThatThrownBy(() -> candidate.assertIdentity("asha@example.com"))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("CANDIDATE_REMOVED"));
    }

    @Test
    void removingTwiceIsRejected() {
        ExamCandidate candidate = registered();
        candidate.remove();

        assertThatThrownBy(candidate::remove)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("CANDIDATE_ALREADY_REMOVED"));
    }

    @Test
    void markInviteSentRecordsTimestamp() {
        ExamCandidate candidate = registered();

        candidate.markInviteSent(NOW.plusSeconds(60));

        assertThat(candidate.hasBeenInvited()).isTrue();
        assertThat(candidate.getInviteSentAt()).isEqualTo(NOW.plusSeconds(60));
    }

    @Test
    void fullNameCombinesFirstAndLast() {
        assertThat(registered().fullName()).isEqualTo("Asha Rao");
    }

    @Test
    void reconstitutePreservesState() {
        UUID id = UUID.randomUUID();
        ExamCandidate candidate = ExamCandidate.reconstitute(
                id, INSTITUTION, EXAM, "Bilal", "Khan", new Email("bilal@example.com"), "CS-02", "B",
                CandidateStatus.REMOVED, new InviteToken("tok-9"), NOW.plusSeconds(30), NOW);

        assertThat(candidate.getId()).isEqualTo(id);
        assertThat(candidate.getStatus()).isEqualTo(CandidateStatus.REMOVED);
        assertThat(candidate.getInviteToken()).isEqualTo(new InviteToken("tok-9"));
        assertThat(candidate.getInviteSentAt()).isEqualTo(NOW.plusSeconds(30));
        assertThat(candidate.getCreatedAt()).isEqualTo(NOW);
    }

    private static ExamCandidate registered() {
        return ExamCandidate.register(INSTITUTION, EXAM, "Asha", "Rao", "asha@example.com", "CS-01", "A", NOW);
    }
}
