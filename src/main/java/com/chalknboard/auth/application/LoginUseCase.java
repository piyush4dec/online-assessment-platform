package com.chalknboard.auth.application;

public interface LoginUseCase {

    TokenPair login(LoginCommand command);
}
