package com.chalknboard.auth.application;

public record PasswordResetConfirmCommand(String token, String newPassword) {
}
