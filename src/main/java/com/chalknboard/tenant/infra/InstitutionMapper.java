package com.chalknboard.tenant.infra;

import com.chalknboard.tenant.domain.Institution;
import com.chalknboard.tenant.domain.Subdomain;

/** Translates between the pure {@link Institution} aggregate and its persistence entity. */
final class InstitutionMapper {

    private InstitutionMapper() {
    }

    static Institution toDomain(InstitutionEntity entity) {
        return Institution.reconstitute(
                entity.getId(),
                new Subdomain(entity.getSubdomain()),
                entity.getName(),
                entity.getContactEmail(),
                entity.getStatus(),
                entity.getCreatedAt());
    }

    static InstitutionEntity toEntity(Institution institution) {
        return new InstitutionEntity(
                institution.getId(),
                institution.getSubdomain().value(),
                institution.getName(),
                institution.getContactEmail(),
                institution.getStatus(),
                institution.getCreatedAt());
    }
}
