package com.chalknboard.tenant.infra;

import com.chalknboard.shared.domain.TenantResolver;
import com.chalknboard.tenant.application.ResolveTenantUseCase;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Cache-aside subdomain → institution id lookup (5 min TTL, HLD §7). Misses are never cached so a
 * newly provisioned institution resolves immediately. A Redis outage degrades to the database.
 */
class CachedTenantResolver implements TenantResolver {

    static final Duration TTL = Duration.ofMinutes(5);
    private static final Logger log = LoggerFactory.getLogger(CachedTenantResolver.class);

    private final ResolveTenantUseCase resolveTenant;
    private final StringRedisTemplate redis;

    CachedTenantResolver(ResolveTenantUseCase resolveTenant, StringRedisTemplate redis) {
        this.resolveTenant = resolveTenant;
        this.redis = redis;
    }

    @Override
    public Optional<UUID> resolveInstitutionId(String subdomain) {
        String key = "tenant:subdomain:" + subdomain.toLowerCase(Locale.ROOT);
        Optional<UUID> cached = readCache(key);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<UUID> resolved = resolveTenant.resolveInstitutionId(subdomain);
        resolved.ifPresent(id -> writeCache(key, id));
        return resolved;
    }

    private Optional<UUID> readCache(String key) {
        try {
            String value = redis.opsForValue().get(key);
            return Optional.ofNullable(value).map(UUID::fromString);
        } catch (DataAccessException ex) {
            log.warn("Tenant cache read failed, falling back to database: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private void writeCache(String key, UUID id) {
        try {
            redis.opsForValue().set(key, id.toString(), TTL);
        } catch (DataAccessException ex) {
            log.warn("Tenant cache write failed: {}", ex.getMessage());
        }
    }
}
