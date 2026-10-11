package com.chalknboard.tenant.infra;

import com.chalknboard.shared.domain.TenantResolver;
import com.chalknboard.tenant.application.ResolveTenantUseCase;
import com.chalknboard.tenant.domain.InstitutionRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Composition root for the tenant context: binds domain ports to their adapters. */
@Configuration
class TenantConfig {

    @Bean
    InstitutionRepository institutionRepository(InstitutionJpaRepository jpa) {
        return new InstitutionJpaAdapter(jpa);
    }

    @Bean
    TenantResolver tenantResolver(ResolveTenantUseCase resolveTenant, StringRedisTemplate redis) {
        return new CachedTenantResolver(resolveTenant, redis);
    }
}
