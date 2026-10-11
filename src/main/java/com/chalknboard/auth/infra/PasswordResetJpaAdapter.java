package com.chalknboard.auth.infra;

import com.chalknboard.auth.domain.PasswordResetRepository;
import com.chalknboard.auth.domain.PasswordResetToken;
import java.util.Optional;
import java.util.UUID;

class PasswordResetJpaAdapter implements PasswordResetRepository {

    private final PasswordResetJpaRepository jpa;

    PasswordResetJpaAdapter(PasswordResetJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(PasswordResetToken token) {
        PasswordResetEntity entity = jpa.findByTokenHash(token.tokenHash())
                .orElseGet(() -> new PasswordResetEntity(
                        UUID.randomUUID(), token.userId(), token.tokenHash(), token.expiresAt()));
        entity.setUsedAt(token.usedAt());
        jpa.save(entity);
    }

    @Override
    public Optional<PasswordResetToken> findByHash(String tokenHash) {
        return jpa.findByTokenHash(tokenHash).map(e -> new PasswordResetToken(
                e.getTokenHash(), e.getUserId(), e.getExpiresAt(), e.getUsedAt()));
    }
}
