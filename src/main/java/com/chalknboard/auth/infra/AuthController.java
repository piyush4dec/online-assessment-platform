package com.chalknboard.auth.infra;

import com.chalknboard.auth.application.ConfirmPasswordResetUseCase;
import com.chalknboard.auth.application.LoginCommand;
import com.chalknboard.auth.application.LoginUseCase;
import com.chalknboard.auth.application.LogoutUseCase;
import com.chalknboard.auth.application.PasswordResetCommand;
import com.chalknboard.auth.application.PasswordResetConfirmCommand;
import com.chalknboard.auth.application.RefreshTokenUseCase;
import com.chalknboard.auth.application.RequestPasswordResetUseCase;
import com.chalknboard.auth.application.TokenPair;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin auth endpoints. The refresh token travels only as an httpOnly, Strict, path-scoped cookie;
 * the access token is returned in the body.
 */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";
    private static final String COOKIE_PATH = "/api/v1/auth";

    record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    record AccessTokenResponse(String accessToken) {
    }

    record PasswordResetRequest(@NotBlank String email) {
    }

    record PasswordResetConfirmRequest(@NotBlank String token, @NotBlank @Size(min = 8) String newPassword) {
    }

    private final LoginUseCase login;
    private final RefreshTokenUseCase refresh;
    private final LogoutUseCase logout;
    private final RequestPasswordResetUseCase requestReset;
    private final ConfirmPasswordResetUseCase confirmReset;
    private final Duration refreshTtl;

    AuthController(LoginUseCase login,
                   RefreshTokenUseCase refresh,
                   LogoutUseCase logout,
                   RequestPasswordResetUseCase requestReset,
                   ConfirmPasswordResetUseCase confirmReset,
                   @Value("${chalknboard.refresh.ttl:7d}") Duration refreshTtl) {
        this.login = login;
        this.refresh = refresh;
        this.logout = logout;
        this.requestReset = requestReset;
        this.confirmReset = confirmReset;
        this.refreshTtl = refreshTtl;
    }

    @PostMapping("/login")
    ResponseEntity<AccessTokenResponse> login(@Valid @RequestBody LoginRequest body) {
        TokenPair pair = login.login(new LoginCommand(body.email(), body.password()));
        return withRefreshCookie(pair, refreshTtl);
    }

    @PostMapping("/refresh")
    ResponseEntity<AccessTokenResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken == null) {
            throw new BusinessRuleException(
                    "REFRESH_TOKEN_INVALID", "Refresh token is missing");
        }
        return withRefreshCookie(refresh.refresh(refreshToken), refreshTtl);
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(
            @AuthenticationPrincipal AuthPrincipal principal,
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        logout.logout(principal == null ? null : principal.jti(), refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
                .build();
    }

    @PostMapping("/request-password-reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestPasswordReset(@Valid @RequestBody PasswordResetRequest body) {
        requestReset.request(new PasswordResetCommand(body.email()));
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.OK)
    void resetPassword(@Valid @RequestBody PasswordResetConfirmRequest body) {
        confirmReset.confirm(new PasswordResetConfirmCommand(body.token(), body.newPassword()));
    }

    private static ResponseEntity<AccessTokenResponse> withRefreshCookie(TokenPair pair, Duration ttl) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(pair.refreshToken(), ttl).toString())
                .body(new AccessTokenResponse(pair.accessToken()));
    }

    static ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
