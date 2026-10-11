package com.chalknboard.auth.application;

public interface LogoutUseCase {

    void logout(String accessTokenId, String refreshTokenId);
}
