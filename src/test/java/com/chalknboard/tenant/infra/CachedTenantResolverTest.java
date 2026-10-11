package com.chalknboard.tenant.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.tenant.application.ResolveTenantUseCase;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class CachedTenantResolverTest {

    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final ResolveTenantUseCase useCase = mock(ResolveTenantUseCase.class);
    private CachedTenantResolver resolver;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(values);
        resolver = new CachedTenantResolver(useCase, redis);
    }

    @Test
    void cacheHitSkipsDatabase() {
        UUID id = UUID.randomUUID();
        when(values.get("tenant:subdomain:stxaviers")).thenReturn(id.toString());

        assertThat(resolver.resolveInstitutionId("stxaviers")).contains(id);
        verify(useCase, never()).resolveInstitutionId(anyString());
    }

    @Test
    void cacheMissLoadsFromDatabaseAndCachesWithFiveMinuteTtl() {
        UUID id = UUID.randomUUID();
        when(values.get("tenant:subdomain:stxaviers")).thenReturn(null);
        when(useCase.resolveInstitutionId("stxaviers")).thenReturn(Optional.of(id));

        assertThat(resolver.resolveInstitutionId("stxaviers")).contains(id);
        verify(values).set("tenant:subdomain:stxaviers", id.toString(), Duration.ofMinutes(5));
    }

    @Test
    void unknownTenantIsNotCached() {
        when(values.get(anyString())).thenReturn(null);
        when(useCase.resolveInstitutionId("ghost")).thenReturn(Optional.empty());

        assertThat(resolver.resolveInstitutionId("ghost")).isEmpty();
        verify(values, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void keyIsCaseInsensitive() {
        when(values.get("tenant:subdomain:stxaviers")).thenReturn(UUID.randomUUID().toString());

        resolver.resolveInstitutionId("StXaviers");

        verify(values).get("tenant:subdomain:stxaviers");
    }

    @Test
    void redisReadFailureFallsBackToDatabase() {
        UUID id = UUID.randomUUID();
        when(values.get(anyString())).thenThrow(new QueryTimeoutException("redis down"));
        when(useCase.resolveInstitutionId("stxaviers")).thenReturn(Optional.of(id));

        assertThat(resolver.resolveInstitutionId("stxaviers")).contains(id);
    }

    @Test
    void redisWriteFailureStillReturnsResolvedTenant() {
        UUID id = UUID.randomUUID();
        when(values.get(anyString())).thenReturn(null);
        when(useCase.resolveInstitutionId("stxaviers")).thenReturn(Optional.of(id));
        org.mockito.Mockito.doThrow(new QueryTimeoutException("redis down"))
                .when(values).set(anyString(), anyString(), any(Duration.class));

        assertThat(resolver.resolveInstitutionId("stxaviers")).contains(id);
    }
}
