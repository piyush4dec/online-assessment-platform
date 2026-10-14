package com.chalknboard.auth.infra;

import com.chalknboard.auth.domain.RefreshTokenPayload;
import com.chalknboard.auth.domain.TokenStore;
import com.chalknboard.shared.domain.UserRole;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Refresh tokens as Redis hashes at {@code refresh:{tokenId}} with a sliding-free fixed TTL. */
class RedisTokenStore implements TokenStore {

    private static final String PREFIX = "refresh:";
    private static final String USER_ID = "userId";
    private static final String ROLE = "role";
    private static final String INSTITUTION_ID = "institutionId";

    private final StringRedisTemplate redis;
    private final Duration ttl;

    RedisTokenStore(StringRedisTemplate redis, Duration ttl) {
        this.redis = redis;
        this.ttl = ttl;
    }

    @Override
    public void storeRefresh(String tokenId, RefreshTokenPayload payload) {
        String key = PREFIX + tokenId;
        redis.opsForHash().putAll(key, Map.of(
                USER_ID, payload.userId().toString(),
                ROLE, payload.role().name(),
                INSTITUTION_ID, payload.institutionId().toString()));
        redis.expire(key, ttl);
    }

    @Override
    public Optional<RefreshTokenPayload> findRefresh(String tokenId) {
        Map<Object, Object> entries = redis.opsForHash().entries(PREFIX + tokenId);
        if (entries == null || entries.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new RefreshTokenPayload(
                UUID.fromString(java.util.Objects.requireNonNull((String) entries.get(USER_ID), "missing field: userId")),
                UserRole.valueOf(java.util.Objects.requireNonNull((String) entries.get(ROLE), "missing field: role")),
                UUID.fromString(java.util.Objects.requireNonNull((String) entries.get(INSTITUTION_ID), "missing field: institutionId"))));
    }

    @Override
    public void deleteRefresh(String tokenId) {
        redis.delete(PREFIX + tokenId);
    }
}
