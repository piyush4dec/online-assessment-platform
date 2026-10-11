package com.chalknboard.tenant.application;

import java.util.Optional;
import java.util.UUID;

/** Inbound port: resolve a subdomain to the id of an active institution. */
public interface ResolveTenantUseCase {

    Optional<UUID> resolveInstitutionId(String subdomain);
}
