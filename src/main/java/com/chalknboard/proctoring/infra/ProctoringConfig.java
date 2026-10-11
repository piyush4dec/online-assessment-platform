package com.chalknboard.proctoring.infra;

import com.chalknboard.proctoring.domain.ActivityLogRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composition root for the proctoring context. */
@Configuration
class ProctoringConfig {

    @Bean
    ActivityLogRepository activityLogRepository(ActivityLogJpaRepository jpa) {
        return new ActivityLogJpaAdapter(jpa);
    }
}
