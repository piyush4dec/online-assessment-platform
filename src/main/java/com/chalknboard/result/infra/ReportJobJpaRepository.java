package com.chalknboard.result.infra;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ReportJobJpaRepository extends JpaRepository<ReportJobEntity, UUID> {
}
