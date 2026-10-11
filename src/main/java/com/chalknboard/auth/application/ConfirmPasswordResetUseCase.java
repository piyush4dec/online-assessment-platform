package com.chalknboard.auth.application;

public interface ConfirmPasswordResetUseCase {

    void confirm(PasswordResetConfirmCommand command);
}
