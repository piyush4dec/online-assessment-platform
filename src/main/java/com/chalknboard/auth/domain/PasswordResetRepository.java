package com.chalknboard.auth.domain;

import java.util.Optional;

/** Outbound port for password reset credentials. {@link #save} inserts or updates by token hash. */
public interface PasswordResetRepository {

    void save(PasswordResetToken token);

    Optional<PasswordResetToken> findByHash(String tokenHash);
}
