package com.chalknboard.auth.application;

public interface RefreshTokenUseCase {

    TokenPair refresh(String refreshTokenId);
}
