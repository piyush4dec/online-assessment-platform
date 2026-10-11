package com.chalknboard.auth.domain;

import java.util.Optional;

/** Outbound port: opaque refresh tokens (rotated on every use). Backed by Redis with a TTL. */
public interface TokenStore {

    void storeRefresh(String tokenId, RefreshTokenPayload payload);

    Optional<RefreshTokenPayload> findRefresh(String tokenId);

    void deleteRefresh(String tokenId);
}
