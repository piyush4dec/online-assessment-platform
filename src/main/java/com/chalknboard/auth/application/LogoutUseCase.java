package com.chalknboard.auth.application;

import org.jspecify.annotations.Nullable;

public interface LogoutUseCase {

    void logout(@Nullable String accessTokenId, String refreshTokenId);
}
