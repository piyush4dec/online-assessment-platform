package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.domain.CandidateStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Persistence shape of {@link com.chalknboard.candidate.domain.ExamCandidate}. Kept out of the domain. */
@Entity
@Table(name = "exam_candidates")
class CandidateEntity {

    @Id
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column(nullable = false)
    private String email;

    @Column(name = "roll_number")
    @Nullable
    private String rollNumber;

    @Column
    @Nullable
    private String section;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CandidateStatus status;

    @Column(name = "invite_token", unique = true)
    @Nullable
    private String inviteToken;

    @Column(name = "invite_sent_at")
    @Nullable
    private Instant inviteSentAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @SuppressWarnings("NullAway")
    protected CandidateEntity() {
    }

    CandidateEntity(UUID id, UUID institutionId, UUID examId, String firstName, String lastName,
                    String email, @Nullable String rollNumber, @Nullable String section, CandidateStatus status,
                    @Nullable String inviteToken, @Nullable Instant inviteSentAt, Instant createdAt) {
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

    UUID getId() {
        return id;
    }

    UUID getInstitutionId() {
        return institutionId;
    }

    UUID getExamId() {
        return examId;
    }

    String getFirstName() {
        return firstName;
    }

    String getLastName() {
        return lastName;
    }

    String getEmail() {
        return email;
    }

    @Nullable String getRollNumber() {
        return rollNumber;
    }

    @Nullable String getSection() {
        return section;
    }

    CandidateStatus getStatus() {
        return status;
    }

    @Nullable String getInviteToken() {
        return inviteToken;
    }

    @Nullable Instant getInviteSentAt() {
        return inviteSentAt;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
