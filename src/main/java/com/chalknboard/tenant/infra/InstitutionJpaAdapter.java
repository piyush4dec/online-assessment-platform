package com.chalknboard.tenant.infra;

import com.chalknboard.tenant.domain.Institution;
import com.chalknboard.tenant.domain.InstitutionRepository;
import com.chalknboard.tenant.domain.Subdomain;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the institution repository port. Operates on entities, returns domain. */
class InstitutionJpaAdapter implements InstitutionRepository {

    private final InstitutionJpaRepository jpa;

    InstitutionJpaAdapter(InstitutionJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Institution> findBySubdomain(Subdomain subdomain) {
        return jpa.findBySubdomain(subdomain.value()).map(InstitutionMapper::toDomain);
    }

    @Override
    public Optional<Institution> findById(UUID id) {
        return jpa.findById(id).map(InstitutionMapper::toDomain);
    }

    @Override
    public Institution save(Institution institution) {
        InstitutionEntity saved = jpa.save(InstitutionMapper.toEntity(institution));
        return InstitutionMapper.toDomain(saved);
    }
}
