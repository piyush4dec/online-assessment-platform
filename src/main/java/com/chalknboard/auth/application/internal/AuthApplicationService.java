package com.chalknboard.auth.application.internal;

import com.chalknboard.auth.application.ConfirmPasswordResetUseCase;
import com.chalknboard.auth.application.LoginCommand;
import com.chalknboard.auth.application.LoginUseCase;
import com.chalknboard.auth.application.LogoutUseCase;
import com.chalknboard.auth.application.PasswordResetCommand;
import com.chalknboard.auth.application.PasswordResetConfirmCommand;
import com.chalknboard.auth.application.RefreshTokenUseCase;
import com.chalknboard.auth.application.RequestPasswordResetUseCase;
import com.chalknboard.auth.application.TokenPair;
import com.chalknboard.shared.domain.Email;
import com.chalknboard.auth.domain.HashedPassword;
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
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin authentication: login, refresh rotation, logout, and password reset. */
@Service
@Transactional
public class AuthApplicationService implements LoginUseCase, RefreshTokenUseCase, LogoutUseCase,
        RequestPasswordResetUseCase, ConfirmPasswordResetUseCase {

    /** Access tokens live 15 min, so a revocation entry needs to outlive them for the same span. */
    static final Duration REVOCATION_WINDOW = Duration.ofMinutes(15);

    private static final Logger log = LoggerFactory.getLogger(AuthApplicationService.class);

    private final UserRepository userRepository;
    private final PasswordResetRepository resetRepository;
    private final JwtPort jwtPort;
    private final TokenStore tokenStore;
    private final JobQueue jobQueue;
    private final AppClock clock;

    public AuthApplicationService(UserRepository userRepository,
                                  PasswordResetRepository resetRepository,
                                  JwtPort jwtPort,
                                  TokenStore tokenStore,
                                  JobQueue jobQueue,
                                  AppClock clock) {
        this.userRepository = userRepository;
        this.resetRepository = resetRepository;
        this.jwtPort = jwtPort;
        this.tokenStore = tokenStore;
        this.jobQueue = jobQueue;
        this.clock = clock;
    }

    @Override
    public TokenPair login(LoginCommand command) {
        UUID institutionId = TenantContext.require();
        // Malformed or unknown email and wrong password share one code to prevent enumeration.
        User user = findActiveUser(command.email(), institutionId)
                .filter(u -> u.verifyPassword(command.password()))
                .orElseThrow(() -> {
                    // Email only — never log passwords or tokens.
                    log.warn("Login failed email='{}'", command.email());
                    return new BusinessRuleException("INVALID_CREDENTIALS", "Invalid email or password");
                });

        String refreshToken = UUID.randomUUID().toString();
        tokenStore.storeRefresh(refreshToken,
                new RefreshTokenPayload(user.getId(), user.getRole(), user.getInstitutionId()));
        return new TokenPair(issueAccess(user.getId(), user.getInstitutionId(), user.getRole()), refreshToken);
    }

    @Override
    public TokenPair refresh(String refreshTokenId) {
        RefreshTokenPayload payload = tokenStore.findRefresh(refreshTokenId)
                .orElseThrow(() -> new BusinessRuleException("REFRESH_TOKEN_INVALID", "Refresh token is invalid"));
        // Validate the user is still active; result unused — throws if not found or inactive.
        var unused = userRepository.findById(payload.userId())
                .filter(User::isActive)
                .orElseThrow(() -> new BusinessRuleException("REFRESH_TOKEN_INVALID", "Refresh token is invalid"));
        tokenStore.deleteRefresh(refreshTokenId);

        String rotated = UUID.randomUUID().toString();
        tokenStore.storeRefresh(rotated, payload);
        return new TokenPair(
                issueAccess(payload.userId(), payload.institutionId(), payload.role()), rotated);
    }

    @Override
    public void logout(@Nullable String accessTokenId, String refreshTokenId) {
        if (accessTokenId != null) {
            jwtPort.revoke(accessTokenId, REVOCATION_WINDOW);
        }
        if (refreshTokenId != null) {
            tokenStore.deleteRefresh(refreshTokenId);
        }
    }

    @Override
    public void request(PasswordResetCommand command) {
        UUID institutionId = TenantContext.require();
        // Silent no-op for unknown addresses — the caller must not learn which emails exist.
        findActiveUser(command.email(), institutionId).ifPresent(user -> {
            PasswordResetToken.Issued issued = PasswordResetToken.issue(user.getId(), clock.now());
            resetRepository.save(issued.token());
            jobQueue.enqueue(JobQueue.JobType.SEND_PASSWORD_RESET, Map.of(
                    "userId", user.getId().toString(),
                    "email", user.getEmail().value(),
                    "rawToken", issued.rawToken()));
            log.info("Password reset requested userId={}", user.getId());
        });
    }

    @Override
    public void confirm(PasswordResetConfirmCommand command) {
        UUID institutionId = TenantContext.require();
        var now = clock.now();
        PasswordResetToken token = resetRepository.findByHash(PasswordResetToken.hash(command.token()))
                .filter(t -> t.isValid(now))
                .orElseThrow(() -> new BusinessRuleException("RESET_TOKEN_INVALID", "Reset link is invalid or expired"));

        User user = userRepository.findById(token.userId())
                .filter(u -> u.getInstitutionId().equals(institutionId))
                .orElseThrow(() -> new ResourceNotFoundException("User", token.userId()));

        user.resetPasswordWith(HashedPassword.hash(command.newPassword()));
        userRepository.save(user);
        resetRepository.save(token.markUsed(now));
    }

    private Optional<User> findActiveUser(String rawEmail, UUID institutionId) {
        Email email;
        try {
            email = Email.of(rawEmail);
        } catch (BusinessRuleException malformed) {
            return Optional.empty();
        }
        return userRepository.findByEmailAndInstitution(email, institutionId).filter(User::isActive);
    }

    private String issueAccess(UUID userId, UUID institutionId, UserRole role) {
        return jwtPort.issueAdminToken(userId, institutionId, role);
    }
}
