package com.chalknboard.auth.application;

import com.chalknboard.auth.application.internal.AuthApplicationService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.shared.domain.Email;
import com.chalknboard.auth.domain.ports.JwtPort;
import com.chalknboard.auth.domain.PasswordResetRepository;
import com.chalknboard.auth.domain.PasswordResetToken;
import com.chalknboard.auth.domain.RefreshTokenPayload;
import com.chalknboard.auth.domain.TokenStore;
import com.chalknboard.auth.domain.User;
import com.chalknboard.auth.domain.UserRepository;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.JobQueue;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.testsupport.TenantScope;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

class AuthApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");
    private static final String PASSWORD = "correct-horse";

    private final UUID institution = UUID.randomUUID();

    @RegisterExtension
    TenantScope tenantScope = new TenantScope(() -> institution);
    private final InMemoryUsers users = new InMemoryUsers();
    private final InMemoryResets resets = new InMemoryResets();
    private final InMemoryRefreshTokens refreshTokens = new InMemoryRefreshTokens();
    private final JwtPort jwtPort = mock(JwtPort.class);
    private final JobQueue jobQueue = mock(JobQueue.class);
    private AuthApplicationService service;
    private User admin;

    @BeforeEach
    void setUp() {
        service = new AuthApplicationService(users, resets, jwtPort, refreshTokens, jobQueue,
                new AppClock(Clock.fixed(NOW, ZoneOffset.UTC)));
        when(jwtPort.issueAdminToken(any(), any(), any())).thenReturn("access-jwt");
        admin = users.add(User.register(institution, "admin@sx.edu", PASSWORD, UserRole.INSTITUTION_ADMIN, NOW));
    }

    @Test
    void loginWithCorrectCredentialsReturnsAccessAndRefreshTokens() {
        TokenPair pair = service.login(new LoginCommand("admin@sx.edu", PASSWORD));

        assertThat(pair.accessToken()).isEqualTo("access-jwt");
        assertThat(pair.refreshToken()).isNotBlank();
        assertThat(refreshTokens.get(pair.refreshToken()))
                .contains(new RefreshTokenPayload(admin.getId(), UserRole.INSTITUTION_ADMIN, institution));
        verify(jwtPort).issueAdminToken(admin.getId(), institution, UserRole.INSTITUTION_ADMIN);
    }

    @Test
    void loginIsCaseInsensitiveOnEmail() {
        assertThat(service.login(new LoginCommand("ADMIN@sx.edu", PASSWORD)).accessToken()).isEqualTo("access-jwt");
    }

    @Test
    void wrongPasswordReturnsInvalidCredentials() {
        assertInvalidCredentials(() -> service.login(new LoginCommand("admin@sx.edu", "wrong-password")));
    }

    @Test
    void unknownEmailReturnsTheSameInvalidCredentialsCode() {
        assertInvalidCredentials(() -> service.login(new LoginCommand("nobody@sx.edu", PASSWORD)));
    }

    @Test
    void malformedEmailReturnsTheSameInvalidCredentialsCode() {
        assertInvalidCredentials(() -> service.login(new LoginCommand("not-an-email", PASSWORD)));
    }

    @Test
    void inactiveUserCannotLogin() {
        admin.deactivate();

        assertInvalidCredentials(() -> service.login(new LoginCommand("admin@sx.edu", PASSWORD)));
    }

    @Test
    void userFromAnotherInstitutionCannotLogin() {
        TenantContext.runAs(UUID.randomUUID(), () -> assertInvalidCredentials(
                () -> service.login(new LoginCommand("admin@sx.edu", PASSWORD))));
    }

    @Test
    void refreshRotatesTheRefreshToken() {
        TokenPair first = service.login(new LoginCommand("admin@sx.edu", PASSWORD));

        TokenPair rotated = service.refresh(first.refreshToken());

        assertThat(rotated.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(refreshTokens.get(first.refreshToken())).isEmpty();
        assertThat(refreshTokens.get(rotated.refreshToken())).isPresent();
        assertThat(rotated.accessToken()).isEqualTo("access-jwt");
    }

    @Test
    void reusingARotatedRefreshTokenFails() {
        TokenPair first = service.login(new LoginCommand("admin@sx.edu", PASSWORD));
        service.refresh(first.refreshToken());

        assertThatThrownBy(() -> service.refresh(first.refreshToken()))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("REFRESH_TOKEN_INVALID"));
    }

    @Test
    void refreshWithUnknownTokenFails() {
        assertThatThrownBy(() -> service.refresh("made-up"))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("REFRESH_TOKEN_INVALID"));
    }

    @Test
    void refreshFailsOnceTheUserIsDeactivated() {
        TokenPair pair = service.login(new LoginCommand("admin@sx.edu", PASSWORD));
        admin.deactivate();

        assertThatThrownBy(() -> service.refresh(pair.refreshToken()))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("REFRESH_TOKEN_INVALID"));
    }

    @Test
    void logoutRevokesAccessTokenAndDeletesRefreshToken() {
        TokenPair pair = service.login(new LoginCommand("admin@sx.edu", PASSWORD));

        service.logout("jti-123", pair.refreshToken());

        verify(jwtPort).revoke("jti-123", Duration.ofMinutes(15));
        assertThat(refreshTokens.get(pair.refreshToken())).isEmpty();
    }

    @Test
    void logoutWithoutCredentialsIsANoOp() {
        service.logout(null, null);

        verify(jwtPort, never()).revoke(anyString(), any());
    }

    @Test
    void requestResetStoresOnlyHashAndEnqueuesEmailWithRawToken() {
        service.request(new PasswordResetCommand("admin@sx.edu"));

        ArgumentCaptor<Map<String, String>> payload = payloadCaptor();
        verify(jobQueue).enqueue(eq(JobQueue.JobType.SEND_PASSWORD_RESET), payload.capture());
        String raw = payload.getValue().get("rawToken");
        assertThat(payload.getValue()).containsEntry("email", "admin@sx.edu");
        assertThat(resets.get(PasswordResetToken.hash(raw))).isPresent();
        assertThat(resets.get(raw)).isEmpty();
    }

    @Test
    void requestResetForUnknownEmailSilentlyDoesNothing() {
        service.request(new PasswordResetCommand("ghost@sx.edu"));

        verify(jobQueue, never()).enqueue(any(), any());
        assertThat(resets.count()).isZero();
    }

    @Test
    void requestResetForMalformedEmailSilentlyDoesNothing() {
        service.request(new PasswordResetCommand("nope"));

        verify(jobQueue, never()).enqueue(any(), any());
    }

    @Test
    void confirmResetChangesPasswordAndMarksTokenUsed() {
        service.request(new PasswordResetCommand("admin@sx.edu"));
        String raw = capturedRawToken();

        service.confirm(new PasswordResetConfirmCommand(raw, "brand-new-pass"));

        assertThat(admin.verifyPassword("brand-new-pass")).isTrue();
        assertThat(admin.verifyPassword(PASSWORD)).isFalse();
        assertThat(resets.get(PasswordResetToken.hash(raw)).orElseThrow().usedAt()).isEqualTo(NOW);
    }

    @Test
    void resetTokenCannotBeUsedTwice() {
        service.request(new PasswordResetCommand("admin@sx.edu"));
        String raw = capturedRawToken();
        service.confirm(new PasswordResetConfirmCommand(raw, "brand-new-pass"));

        assertThatThrownBy(() -> service.confirm(new PasswordResetConfirmCommand(raw, "third-password")))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("RESET_TOKEN_INVALID"));
    }

    @Test
    void unknownResetTokenIsRejected() {
        assertThatThrownBy(() -> service.confirm(new PasswordResetConfirmCommand("forged", "brand-new-pass")))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("RESET_TOKEN_INVALID"));
    }

    @Test
    void expiredResetTokenIsRejected() {
        PasswordResetToken.Issued issued = PasswordResetToken.issue(admin.getId(), NOW.minusSeconds(7200));
        resets.save(issued.token());

        assertThatThrownBy(() -> service.confirm(new PasswordResetConfirmCommand(issued.rawToken(), "brand-new-pass")))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("RESET_TOKEN_INVALID"));
    }

    @Test
    void weakNewPasswordIsRejectedAndNothingChanges() {
        service.request(new PasswordResetCommand("admin@sx.edu"));
        String raw = capturedRawToken();

        assertThatThrownBy(() -> service.confirm(new PasswordResetConfirmCommand(raw, "short")))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("PASSWORD_TOO_SHORT"));
        assertThat(admin.verifyPassword(PASSWORD)).isTrue();
    }

    @Test
    void resetTokenForUserOfAnotherInstitutionIsNotFound() {
        service.request(new PasswordResetCommand("admin@sx.edu"));
        String raw = capturedRawToken();

        TenantContext.runAs(UUID.randomUUID(), () -> assertThatThrownBy(
                        () -> service.confirm(new PasswordResetConfirmCommand(raw, "brand-new-pass")))
                .isInstanceOf(ResourceNotFoundException.class));
    }

    private void assertInvalidCredentials(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_CREDENTIALS"));
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<Map<String, String>> payloadCaptor() {
        return ArgumentCaptor.forClass(Map.class);
    }

    private String capturedRawToken() {
        ArgumentCaptor<Map<String, String>> payload = payloadCaptor();
        verify(jobQueue).enqueue(eq(JobQueue.JobType.SEND_PASSWORD_RESET), payload.capture());
        return payload.getValue().get("rawToken");
    }

    // ── In-memory fakes: assert on outcomes, not on mock call sequences ───────────

    static class InMemoryUsers implements UserRepository {

        private final Map<UUID, User> byId = new HashMap<>();

        User add(User user) {
            return save(user);
        }

        @Override
        public Optional<User> findByEmailAndInstitution(Email email, UUID institutionId) {
            return byId.values().stream()
                    .filter(u -> u.getEmail().equals(email) && u.getInstitutionId().equals(institutionId))
                    .findFirst();
        }

        @Override
        public Optional<User> findById(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public User save(User user) {
            byId.put(user.getId(), user);
            return user;
        }
    }

    static class InMemoryResets implements PasswordResetRepository {

        private final Map<String, PasswordResetToken> byHash = new HashMap<>();

        @Override
        public void save(PasswordResetToken token) {
            byHash.put(token.tokenHash(), token);
        }

        @Override
        public Optional<PasswordResetToken> findByHash(String tokenHash) {
            return Optional.ofNullable(byHash.get(tokenHash));
        }

        Optional<PasswordResetToken> get(String hash) {
            return findByHash(hash);
        }

        int count() {
            return byHash.size();
        }
    }

    static class InMemoryRefreshTokens implements TokenStore {

        private final Map<String, RefreshTokenPayload> byId = new HashMap<>();

        @Override
        public void storeRefresh(String tokenId, RefreshTokenPayload payload) {
            byId.put(tokenId, payload);
        }

        @Override
        public Optional<RefreshTokenPayload> findRefresh(String tokenId) {
            return Optional.ofNullable(byId.get(tokenId));
        }

        @Override
        public void deleteRefresh(String tokenId) {
            byId.remove(tokenId);
        }

        Optional<RefreshTokenPayload> get(String tokenId) {
            return findRefresh(tokenId);
        }
    }
}
