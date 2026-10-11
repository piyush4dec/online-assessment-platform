package com.chalknboard.proctoring.infra;

import org.springframework.data.jpa.repository.JpaRepository;

interface ActivityLogJpaRepository extends JpaRepository<ActivityLogEntity, Long> {
}
