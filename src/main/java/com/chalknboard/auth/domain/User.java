package com.chalknboard.auth.domain;

import com.chalknboard.shared.domain.Email;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.UserRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Admin account aggregate. Candidates are not users; they are ExamCandidates (candidate context).
 * Pure domain type: persistence is handled by an infrastructure mapper and JPA entity.
 */
public class User {

    private final UUID id;
    private final Email email;
    private HashedPassword password;
    private final UUID institutionId;
    private final UserRole role;
    private UserStatus status;
    private final Instant createdAt;

    private User(UUID id, Email email, HashedPassword password, UUID institutionId,
                 UserRole role, UserStatus status, Instant createdAt) {
        this.id = id;
        this.email = email;
        this.password = password;
        this.institutionId = institutionId;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static User register(UUID institutionId, String rawEmail, String rawPassword,
                                UserRole role, Instant now) {
        if (role == UserRole.CANDIDATE) {
            throw new BusinessRuleException("INVALID_USER_ROLE", "Candidates are not admin users");
        }
        return new User(UUID.randomUUID(), Email.of(rawEmail), HashedPassword.hash(rawPassword),
                institutionId, role, UserStatus.ACTIVE, now);
    }

    /** Rebuilds the aggregate from a persisted state. Intended for infrastructure mappers only. */
    public static User reconstitute(UUID id, Email email, HashedPassword password, UUID institutionId,
                                    UserRole role, UserStatus status, Instant createdAt) {
        return new User(id, email, password, institutionId, role, status, createdAt);
    }

    public boolean verifyPassword(String raw) {
        return password.matches(raw);
    }

    public void resetPasswordWith(HashedPassword newPassword) {
        this.password = newPassword;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public void deactivate() {
        this.status = UserStatus.INACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public Email getEmail() {
        return email;
    }

    /** The hashed credential, exposed so infrastructure can persist it. The raw password is never held. */
    public HashedPassword getPassword() {
        return password;
    }

    public UserRole getRole() {
        return role;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public UserStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
