package com.chalknboard.candidate.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.candidate.domain.CandidateRepository;
import com.chalknboard.candidate.domain.CandidateStatus;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.Email;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CandidateApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    private final UUID tenant = UUID.randomUUID();
    private final UUID exam = UUID.randomUUID();
    private final InMemoryCandidates repo = new InMemoryCandidates();
    private CandidateApplicationService service;

    @BeforeEach
    void setUp() {
        service = new CandidateApplicationService(repo, new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)));
        TenantContext.set(tenant);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void registerAddsCandidateScopedToTenant() {
        CandidateResponse response = service.register(exam, command("Asha", "Rao", "asha@example.com"));

        assertThat(response.id()).isNotNull();
        assertThat(response.firstName()).isEqualTo("Asha");
        assertThat(response.email()).isEqualTo("asha@example.com");
        assertThat(response.status()).isEqualTo("REGISTERED");
        assertThat(repo.all().get(0).getInstitutionId()).isEqualTo(tenant);
        assertThat(repo.all().get(0).getExamId()).isEqualTo(exam);
    }

    @Test
    void duplicateEmailForSameExamIsRejected() {
        service.register(exam, command("Asha", "Rao", "asha@example.com"));

        assertCode(() -> service.register(exam, command("Asha", "Again", "ASHA@example.com")),
                "DUPLICATE_CANDIDATE_EMAIL");
    }

    @Test
    void sameEmailInAnotherExamIsAllowed() {
        service.register(exam, command("Asha", "Rao", "asha@example.com"));

        CandidateResponse other = service.register(UUID.randomUUID(), command("Asha", "Rao", "asha@example.com"));

        assertThat(other.id()).isNotNull();
    }

    @Test
    void uploadSkipsDuplicatesAndReportsInvalidRows() {
        service.register(exam, command("Asha", "Rao", "asha@example.com"));

        CsvUploadResult result = service.upload(exam, List.of(
                command("Asha", "Rao", "asha@example.com"),
                command("Bad", "Email", "not-an-email"),
                command("Bilal", "Khan", "bilal@example.com")));

        assertThat(result.registered()).isEqualTo(1);
        assertThat(result.skipped()).isEqualTo(1);
        assertThat(result.errors()).containsExactly("Row 2: INVALID_EMAIL_FORMAT");
    }

    @Test
    void uploadSkipsDuplicatesWithinTheSameFile() {
        CsvUploadResult result = service.upload(exam, List.of(
                command("Asha", "Rao", "asha@example.com"),
                command("Asha", "Rao", "asha@example.com")));

        assertThat(result.registered()).isEqualTo(1);
        assertThat(result.skipped()).isEqualTo(1);
        assertThat(result.errors()).isEmpty();
    }

    @Test
    void removeMarksCandidateRemoved() {
        UUID id = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();

        service.remove(exam, id);

        assertThat(repo.byId.get(id).getStatus()).isEqualTo(CandidateStatus.REMOVED);
    }

    @Test
    void removingUnknownCandidateIsNotFound() {
        assertThatThrownBy(() -> service.remove(exam, UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void candidateFromAnotherExamIsNotFound() {
        UUID id = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();

        assertThatThrownBy(() -> service.remove(UUID.randomUUID(), id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void candidateOwnedByAnotherTenantIsNotFound() {
        UUID id = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();
        TenantContext.set(UUID.randomUUID());

        assertThatThrownBy(() -> service.remove(exam, id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listIsScopedToTenant() {
        service.register(exam, command("Asha", "Rao", "asha@example.com"));
        TenantContext.set(UUID.randomUUID());

        service.register(exam, command("Other", "Tenant", "other@example.com"));

        TenantContext.set(tenant);
        assertThat(service.list(exam)).extracting(CandidateResponse::firstName).containsExactly("Asha");
    }

    @Test
    void verifyAndGetReturnsCandidateWhenTokenAndEmailMatch() {
        UUID id = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();
        ExamCandidate candidate = repo.byId.get(id);
        candidate.assignToken(com.chalknboard.candidate.domain.InviteToken.of("tok-123"));
        repo.save(candidate);
        TenantContext.clear();

        ExamCandidate verified = service.verifyAndGet("tok-123", "asha@example.com", exam);

        assertThat(verified.getId()).isEqualTo(id);
    }

    @Test
    void verifyAndGetRejectsWrongEmail() {
        UUID id = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();
        ExamCandidate candidate = repo.byId.get(id);
        candidate.assignToken(com.chalknboard.candidate.domain.InviteToken.of("tok-123"));
        repo.save(candidate);
        TenantContext.clear();

        assertCode(() -> service.verifyAndGet("tok-123", "someone@else.com", exam), "EMAIL_MISMATCH");
    }

    @Test
    void verifyAndGetRejectsUnknownToken() {
        TenantContext.clear();

        assertCode(() -> service.verifyAndGet("nope", "asha@example.com", exam), "INVALID_INVITE_TOKEN");
    }

    @Test
    void pendingInvitationsAssignsTokensAndSkipsAlreadyInvited() {
        UUID first = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();
        UUID second = service.register(exam, command("Bilal", "Khan", "bilal@example.com")).id();
        TenantContext.clear();

        var firstBatch = service.pendingInvitations(exam);
        assertThat(firstBatch).hasSize(2);
        assertThat(firstBatch).allSatisfy(v -> assertThat(v.inviteToken()).isNotBlank());
        assertThat(firstBatch).extracting(CandidateContactView::candidateId)
                .containsExactlyInAnyOrder(first, second);

        // Mark one as invited: the next batch must skip it and keep the token stable.
        service.markInviteSent(first);
        String firstToken = service.contactOf(first).orElseThrow().inviteToken();

        var secondBatch = service.pendingInvitations(exam);
        assertThat(secondBatch).extracting(CandidateContactView::candidateId).containsExactly(second);
        assertThat(service.contactOf(first).orElseThrow().inviteToken()).isEqualTo(firstToken);
    }

    @Test
    void registeredCandidatesExcludesRemovedAndCarriesDetails() {
        UUID kept = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();
        UUID removed = service.register(exam, command("Bilal", "Khan", "bilal@example.com")).id();
        service.remove(exam, removed);
        TenantContext.clear();

        var registered = service.registeredCandidates(exam);

        assertThat(registered).hasSize(1);
        assertThat(registered.get(0).candidateId()).isEqualTo(kept);
        assertThat(registered.get(0).email()).isEqualTo("asha@example.com");
        assertThat(registered.get(0).fullName()).isEqualTo("Asha Rao");
    }

    @Test
    void markInviteSentStampsTheInvitation() {
        UUID id = service.register(exam, command("Asha", "Rao", "asha@example.com")).id();
        TenantContext.clear();

        service.markInviteSent(id);

        assertThat(repo.byId.get(id).hasBeenInvited()).isTrue();
        assertThat(repo.byId.get(id).getInviteSentAt()).isEqualTo(NOW);
    }

    @Test
    void contactOfIsEmptyForAnUnknownCandidate() {
        assertThat(service.contactOf(UUID.randomUUID())).isEmpty();
    }

    @Test
    void rosterExcludesRemovedCandidatesAndCarriesDisplayFields() {
        UUID kept = service.register(exam,
                new AddCandidateCommand("Asha", "Rao", "asha@example.com", "R-1", "A")).id();
        UUID removed = service.register(exam, command("Bilal", "Khan", "bilal@example.com")).id();
        service.remove(exam, removed);
        TenantContext.clear();

        var roster = service.roster(exam);

        assertThat(roster).hasSize(1);
        assertThat(roster.get(0).candidateId()).isEqualTo(kept);
        assertThat(roster.get(0).fullName()).isEqualTo("Asha Rao");
        assertThat(roster.get(0).rollNumber()).isEqualTo("R-1");
        assertThat(roster.get(0).email()).isEqualTo("asha@example.com");
    }

    @Test
    void rosterByIdIsEmptyForAnUnknownCandidate() {
        assertThat(service.byId(UUID.randomUUID())).isEmpty();
    }

    private static AddCandidateCommand command(String first, String last, String email) {
        return new AddCandidateCommand(first, last, email, null, null);
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
    }

    static class InMemoryCandidates implements CandidateRepository {

        private final Map<UUID, ExamCandidate> byId = new HashMap<>();

        @Override
        public ExamCandidate save(ExamCandidate candidate) {
            byId.put(candidate.getId(), candidate);
            return candidate;
        }

        @Override
        public Optional<ExamCandidate> findById(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<ExamCandidate> findByTokenAndExam(String inviteToken, UUID examId) {
            return byId.values().stream()
                    .filter(c -> c.getInviteToken() != null && c.getInviteToken().value().equals(inviteToken))
                    .filter(c -> c.getExamId().equals(examId))
                    .findFirst();
        }

        @Override
        public Optional<ExamCandidate> findByEmailAndExam(Email email, UUID examId) {
            return byId.values().stream()
                    .filter(c -> c.getEmail().equals(email) && c.getExamId().equals(examId))
                    .findFirst();
        }

        @Override
        public List<ExamCandidate> findByExamId(UUID examId) {
            List<ExamCandidate> result = new ArrayList<>();
            for (ExamCandidate candidate : byId.values()) {
                if (candidate.getExamId().equals(examId)) {
                    result.add(candidate);
                }
            }
            return result;
        }

        @Override
        public int countByExamId(UUID examId) {
            return findByExamId(examId).size();
        }

        @Override
        public boolean existsByEmailAndExam(Email email, UUID examId) {
            return findByEmailAndExam(email, examId).isPresent();
        }

        List<ExamCandidate> all() {
            return new ArrayList<>(byId.values());
        }
    }
}
