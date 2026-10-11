package com.chalknboard.shared.domain;

import java.util.Optional;
import java.util.UUID;

/** Outbound port: maps an institution subdomain to its id (only active institutions resolve). */
public interface TenantResolver {

    Optional<UUID> resolveInstitutionId(String subdomain);
}
