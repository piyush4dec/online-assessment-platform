package com.chalknboard.candidate.domain;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.Email;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Candidate aggregate: an exam-scoped participant. Pure domain type: persistence is handled by an
 * infrastructure mapper and JPA entity.
 */
public class ExamCandidate {

    private final UUID id;
    private final UUID institutionId;
    private final UUID examId;
    private final String firstName;
    private final String lastName;
    private final Email email;
    private final String rollNumber;
    private final String section;
    private CandidateStatus status;
    private InviteToken inviteToken;
    private Instant inviteSentAt;
    private final Instant createdAt;

    private ExamCandidate(UUID id, UUID institutionId, UUID examId, String firstName, String lastName,
                          Email email, String rollNumber, String section, CandidateStatus status,
                          InviteToken inviteToken, Instant inviteSentAt, Instant createdAt) {
        this.id = id;
        this.institutionId = institutionId;
        this.examId = examId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.rollNumber = rollNumber;
        this.section = section;
        this.status = status;
        this.inviteToken = inviteToken;
        this.inviteSentAt = inviteSentAt;
        this.createdAt = createdAt;
    }

    public static ExamCandidate register(UUID institutionId, UUID examId, String firstName, String lastName,
                                         String rawEmail, String rollNumber, String section, Instant now) {
        return new ExamCandidate(UUID.randomUUID(),
                Objects.requireNonNull(institutionId, "institutionId"),
                Objects.requireNonNull(examId, "examId"),
                requireName(firstName, "firstName"),
                requireName(lastName, "lastName"),
                Email.of(rawEmail),
                trimToNull(rollNumber), trimToNull(section),
                CandidateStatus.REGISTERED, null, null, now);
    }

    /** Rebuilds the aggregate from persisted state. Intended for infrastructure mappers only. */
    public static ExamCandidate reconstitute(UUID id, UUID institutionId, UUID examId, String firstName,
                                             String lastName, Email email, String rollNumber, String section,
                                             CandidateStatus status, InviteToken inviteToken,
                                             Instant inviteSentAt, Instant createdAt) {
        return new ExamCandidate(id, institutionId, examId, firstName, lastName, email, rollNumber,
                section, status, inviteToken, inviteSentAt, createdAt);
    }

    public void assignToken(InviteToken token) {
        this.inviteToken = Objects.requireNonNull(token, "token");
    }

    public void markInviteSent(Instant now) {
        this.inviteSentAt = now;
    }

    public void remove() {
        if (status == CandidateStatus.REMOVED) {
            throw new BusinessRuleException("CANDIDATE_ALREADY_REMOVED");
        }
        this.status = CandidateStatus.REMOVED;
    }

    /**
     * Identity check at exam start: the email the candidate types must match the registered one.
     * Removed candidates can never start.
     */
    public void assertIdentity(String inputEmail) {
        if (inputEmail == null || !email.value().equalsIgnoreCase(inputEmail.trim())) {
            throw new BusinessRuleException("EMAIL_MISMATCH");
        }
        if (status == CandidateStatus.REMOVED) {
            throw new BusinessRuleException("CANDIDATE_REMOVED");
        }
    }

    public boolean isRemoved() {
        return status == CandidateStatus.REMOVED;
    }

    public boolean hasBeenInvited() {
        return inviteSentAt != null;
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public UUID getExamId() {
        return examId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public Email getEmail() {
        return email;
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public String getSection() {
        return section;
    }

    public CandidateStatus getStatus() {
        return status;
    }

    public InviteToken getInviteToken() {
        return inviteToken;
    }

    public Instant getInviteSentAt() {
        return inviteSentAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static String requireName(String name, String field) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("NAME_REQUIRED", field + " is required");
        }
        return name.trim();
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
