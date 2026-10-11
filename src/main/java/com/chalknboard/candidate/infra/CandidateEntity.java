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
    private String rollNumber;

    @Column
    private String section;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CandidateStatus status;

    @Column(name = "invite_token", unique = true)
    private String inviteToken;

    @Column(name = "invite_sent_at")
    private Instant inviteSentAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CandidateEntity() {
    }

    CandidateEntity(UUID id, UUID institutionId, UUID examId, String firstName, String lastName,
                    String email, String rollNumber, String section, CandidateStatus status,
                    String inviteToken, Instant inviteSentAt, Instant createdAt) {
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

    String getRollNumber() {
        return rollNumber;
    }

    String getSection() {
        return section;
    }

    CandidateStatus getStatus() {
        return status;
    }

    String getInviteToken() {
        return inviteToken;
    }

    Instant getInviteSentAt() {
        return inviteSentAt;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
