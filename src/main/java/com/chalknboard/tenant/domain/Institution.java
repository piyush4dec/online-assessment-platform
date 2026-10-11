package com.chalknboard.tenant.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate root for a tenant (school, college, or company). Pure domain type: no persistence or
 * framework concerns leak in. Persistence is handled by an infrastructure adapter and a mapper.
 */
public class Institution {

    private final UUID id;
    private final Subdomain subdomain;
    private final String name;
    private final String contactEmail;
    private InstitutionStatus status;
    private final Instant createdAt;

    private Institution(UUID id, Subdomain subdomain, String name, String contactEmail,
                        InstitutionStatus status, Instant createdAt) {
        this.id = id;
        this.subdomain = subdomain;
        this.name = name;
        this.contactEmail = contactEmail;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static Institution provision(String name, String rawSubdomain, String contactEmail) {
        return new Institution(UUID.randomUUID(), Subdomain.of(rawSubdomain),
                Objects.requireNonNull(name, "name").trim(), contactEmail,
                InstitutionStatus.ACTIVE, Instant.now());
    }

    /** Rebuilds the aggregate from persisted state. Intended for infrastructure mappers only. */
    public static Institution reconstitute(UUID id, Subdomain subdomain, String name, String contactEmail,
                                           InstitutionStatus status, Instant createdAt) {
        return new Institution(id, subdomain, name, contactEmail, status, createdAt);
    }

    public boolean isActive() {
        return status == InstitutionStatus.ACTIVE;
    }

    /** Inactive institutions no longer resolve, so their users are locked out of the tenant. */
    public void deactivate() {
        this.status = InstitutionStatus.INACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public Subdomain getSubdomain() {
        return subdomain;
    }

    public String getName() {
        return name;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public InstitutionStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
