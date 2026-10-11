package com.chalknboard.tenant.infra;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface InstitutionJpaRepository extends JpaRepository<InstitutionEntity, UUID> {

    Optional<InstitutionEntity> findBySubdomain(String subdomain);
}
