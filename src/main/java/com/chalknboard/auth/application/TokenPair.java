package com.chalknboard.auth.application;

/** Access token (returned in the body) and refresh token (delivered as an httpOnly cookie). */
public record TokenPair(String accessToken, String refreshToken) {
}
