package com.chalknboard.tenant.infra;

import com.chalknboard.tenant.domain.InstitutionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Persistence shape of {@link com.chalknboard.tenant.domain.Institution}. Kept out of the domain. */
@Entity
@Table(name = "institutions")
class InstitutionEntity {

    @Id
    private UUID id;

    @Column(name = "subdomain", nullable = false, unique = true)
    private String subdomain;

    @Column(nullable = false)
    private String name;

    @Column(name = "contact_email")
    private String contactEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InstitutionStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @SuppressWarnings("NullAway")
    protected InstitutionEntity() {
    }

    InstitutionEntity(UUID id, String subdomain, String name, String contactEmail,
                      InstitutionStatus status, Instant createdAt) {
        this.id = id;
        this.subdomain = subdomain;
        this.name = name;
        this.contactEmail = contactEmail;
        this.status = status;
        this.createdAt = createdAt;
    }

    UUID getId() {
        return id;
    }

    String getSubdomain() {
        return subdomain;
    }

    String getName() {
        return name;
    }

    String getContactEmail() {
        return contactEmail;
    }

    InstitutionStatus getStatus() {
        return status;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
