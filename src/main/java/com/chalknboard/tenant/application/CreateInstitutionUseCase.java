package com.chalknboard.tenant.application;

/** Inbound port: provision a new institution (dev-seed only in MVP1). */
public interface CreateInstitutionUseCase {

    InstitutionResponse create(CreateInstitutionCommand command);
}
