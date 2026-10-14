package com.chalknboard.candidate.application.internal;

import com.chalknboard.candidate.application.AddCandidateCommand;
import com.chalknboard.candidate.application.CandidateContactView;
import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.candidate.application.CandidateNotificationUseCase;
import com.chalknboard.candidate.application.CandidateResponse;
import com.chalknboard.candidate.application.CandidateRosterUseCase;
import com.chalknboard.candidate.application.CandidateRosterView;
import com.chalknboard.candidate.application.CsvUploadResult;
import com.chalknboard.candidate.application.ListCandidatesUseCase;
import com.chalknboard.candidate.application.RegisterCandidateUseCase;
import com.chalknboard.candidate.application.RemoveCandidateUseCase;
import com.chalknboard.candidate.application.UploadCandidatesUseCase;
import com.chalknboard.candidate.application.VerifyCandidateUseCase;
import com.chalknboard.candidate.domain.CandidateRepository;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.candidate.domain.InviteToken;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.Email;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Candidate roster management (exam-scoped) and the invite-token verification query. */
@Service
@Transactional
public class CandidateApplicationService implements RegisterCandidateUseCase, UploadCandidatesUseCase,
        RemoveCandidateUseCase, ListCandidatesUseCase, VerifyCandidateUseCase, CandidateCountUseCase,
        CandidateNotificationUseCase, CandidateRosterUseCase {

    private final CandidateRepository candidates;
    private final AppClock clock;

    private static final Logger log = LoggerFactory.getLogger(CandidateApplicationService.class);

    public CandidateApplicationService(CandidateRepository candidates, AppClock clock) {
        this.candidates = candidates;
        this.clock = clock;
    }

    @Override
    public CandidateResponse register(UUID examId, AddCandidateCommand command) {
        UUID tenant = TenantContext.require();
        Email email = Email.of(command.email());
        if (candidates.existsByEmailAndExam(email, examId)) {
            throw new BusinessRuleException("DUPLICATE_CANDIDATE_EMAIL",
                    "Email already registered for this exam");
        }
        return CandidateResponse.from(candidates.save(ExamCandidate.register(
                tenant, examId, command.firstName(), command.lastName(), email.value(),
                command.rollNumber(), command.section(), clock.now())));
    }

    /**
     * Bulk upload semantics (PRD §3.3.1): duplicates already on the roster are skipped, malformed
     * rows are reported, and the remaining rows are registered.
     */
    @Override
    public CsvUploadResult upload(UUID examId, List<AddCandidateCommand> commands) {
        UUID tenant = TenantContext.require();
        int registered = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < commands.size(); i++) {
            AddCandidateCommand command = commands.get(i);
            try {
                Email email = Email.of(command.email());
                if (!seen.add(email.value()) || candidates.existsByEmailAndExam(email, examId)) {
                    skipped++;
                    continue;
                }
                candidates.save(ExamCandidate.register(tenant, examId, command.firstName(),
                        command.lastName(), email.value(), command.rollNumber(), command.section(),
                        clock.now()));
                registered++;
            } catch (BusinessRuleException invalid) {
                errors.add("Row " + (i + 1) + ": " + invalid.code());
            }
        }
        log.info("Candidate upload examId={} registered={} skipped={} errors={}", examId, registered,
                skipped, errors.size());
        return CsvUploadResult.of(registered, skipped, errors);
    }

    @Override
    public void remove(UUID examId, UUID candidateId) {
        ExamCandidate candidate = requireOwned(examId, candidateId);
        candidate.remove();
        candidates.save(candidate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateResponse> list(UUID examId) {
        UUID tenant = TenantContext.require();
        return candidates.findByExamId(examId).stream()
                .filter(c -> c.getInstitutionId().equals(tenant))
                .map(CandidateResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ExamCandidate verifyAndGet(String inviteToken, String inputEmail, UUID examId) {
        // Candidate-facing path: no tenant context yet, the token + exam identify the candidate.
        ExamCandidate candidate = candidates.findByTokenAndExam(inviteToken, examId)
                .orElseThrow(() -> new BusinessRuleException("INVALID_INVITE_TOKEN", "Invite token is invalid"));
        candidate.assertIdentity(inputEmail);
        return candidate;
    }

    @Override
    @Transactional(readOnly = true)
    public int countRegistered(UUID examId) {
        return (int) candidates.findByExamId(examId).stream().filter(c -> !c.isRemoved()).count();
    }

    // ── NOTIFICATION SOURCE (async worker; no tenant context) ────

    @Override
    public List<CandidateContactView> pendingInvitations(UUID examId) {
        List<CandidateContactView> views = new ArrayList<>();
        for (ExamCandidate candidate : candidates.findByExamId(examId)) {
            if (candidate.isRemoved() || candidate.hasBeenInvited()) {
                continue;
            }
            if (candidate.getInviteToken() == null) {
                candidate.assignToken(InviteToken.of(UUID.randomUUID().toString()));
                candidates.save(candidate);
            }
            views.add(view(candidate));
        }
        return views;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateContactView> registeredCandidates(UUID examId) {
        return candidates.findByExamId(examId).stream()
                .filter(c -> !c.isRemoved())
                .map(CandidateApplicationService::view)
                .toList();
    }

    @Override
    public void markInviteSent(UUID candidateId) {
        candidates.findById(candidateId).ifPresent(candidate -> {
            candidate.markInviteSent(clock.now());
            candidates.save(candidate);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CandidateContactView> contactOf(UUID candidateId) {
        return candidates.findById(candidateId).map(CandidateApplicationService::view);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateRosterView> roster(UUID examId) {
        return candidates.findByExamId(examId).stream()
                .filter(c -> !c.isRemoved())
                .map(CandidateApplicationService::rosterView)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CandidateRosterView> byId(UUID candidateId) {
        return candidates.findById(candidateId).map(CandidateApplicationService::rosterView);
    }

    private static CandidateContactView view(ExamCandidate candidate) {
        return new CandidateContactView(
                candidate.getId(),
                candidate.getEmail().value(),
                candidate.fullName(),
                candidate.getInviteToken() == null ? null : candidate.getInviteToken().value());
    }

    private static CandidateRosterView rosterView(ExamCandidate candidate) {
        return new CandidateRosterView(
                candidate.getId(),
                candidate.fullName(),
                candidate.getRollNumber(),
                candidate.getEmail().value());
    }

    private ExamCandidate requireOwned(UUID examId, UUID candidateId) {
        UUID tenant = TenantContext.require();
        return candidates.findById(candidateId)
                .filter(c -> c.getExamId().equals(examId) && c.getInstitutionId().equals(tenant))
                .orElseThrow(() -> new ResourceNotFoundException("Candidate", candidateId));
    }
}
