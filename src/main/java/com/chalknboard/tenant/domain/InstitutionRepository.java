package com.chalknboard.tenant.domain;

import java.util.Optional;
import java.util.UUID;

/** Outbound port for institution persistence. */
public interface InstitutionRepository {

    Optional<Institution> findBySubdomain(Subdomain subdomain);

    Optional<Institution> findById(UUID id);

    Institution save(Institution institution);
}
