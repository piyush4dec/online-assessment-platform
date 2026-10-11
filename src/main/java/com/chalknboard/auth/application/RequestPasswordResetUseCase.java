package com.chalknboard.auth.application;

public interface RequestPasswordResetUseCase {

    void request(PasswordResetCommand command);
}
