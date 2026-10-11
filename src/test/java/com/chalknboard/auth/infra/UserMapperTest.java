package com.chalknboard.auth.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.auth.domain.HashedPassword;
import com.chalknboard.auth.domain.User;
import com.chalknboard.auth.domain.UserStatus;
import com.chalknboard.shared.domain.Email;
import com.chalknboard.shared.domain.UserRole;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserMapperTest {

    private static final Instant CREATED = Instant.parse("2026-10-11T09:00:00Z");
    private static final UUID INSTITUTION = UUID.randomUUID();

    @Test
    void toEntityFlattensValueObjectsIntoColumns() {
        User user = User.register(INSTITUTION, "Admin@SX.edu", "password123", UserRole.INSTITUTION_ADMIN, CREATED);

        UserEntity entity = UserMapper.toEntity(user);

        assertThat(entity.getId()).isEqualTo(user.getId());
        assertThat(entity.getEmail()).isEqualTo("admin@sx.edu");
        assertThat(entity.getPasswordHash()).isEqualTo(user.getPassword().hash()).startsWith("$2");
        assertThat(entity.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(entity.getRole()).isEqualTo(UserRole.INSTITUTION_ADMIN);
        assertThat(entity.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(entity.getCreatedAt()).isEqualTo(CREATED);
    }

    @Test
    void roundTripPreservesCredentialAndFields() {
        User original = User.register(INSTITUTION, "a@x.com", "old-password", UserRole.INVIGILATOR, CREATED);

        User mapped = UserMapper.toDomain(UserMapper.toEntity(original));

        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getEmail()).isEqualTo(original.getEmail());
        assertThat(mapped.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(mapped.getRole()).isEqualTo(UserRole.INVIGILATOR);
        assertThat(mapped.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(mapped.getCreatedAt()).isEqualTo(CREATED);
        assertThat(mapped.verifyPassword("old-password")).isTrue();
    }

    @Test
    void roundTripPreservesResetPassword() {
        User original = User.register(INSTITUTION, "a@x.com", "old-password", UserRole.INSTITUTION_ADMIN, CREATED);
        original.resetPasswordWith(HashedPassword.hash("new-password"));

        User mapped = UserMapper.toDomain(UserMapper.toEntity(original));

        assertThat(mapped.verifyPassword("new-password")).isTrue();
        assertThat(mapped.verifyPassword("old-password")).isFalse();
    }

    @Test
    void roundTripPreservesDeactivatedStatus() {
        User original = User.register(INSTITUTION, "a@x.com", "password123", UserRole.INSTITUTION_ADMIN, CREATED);
        original.deactivate();

        User mapped = UserMapper.toDomain(UserMapper.toEntity(original));

        assertThat(mapped.isActive()).isFalse();
        assertThat(mapped.getStatus()).isEqualTo(UserStatus.INACTIVE);
    }

    @Test
    void toDomainRebuildsAggregateFromPersistedState() {
        UUID id = UUID.randomUUID();
        UUID institution = UUID.randomUUID();
        UserEntity entity = new UserEntity(id, "stored@x.com", "$2a$12$hash", institution,
                UserRole.INSTITUTION_ADMIN, UserStatus.INACTIVE, CREATED);

        User user = UserMapper.toDomain(entity);

        assertThat(user.getId()).isEqualTo(id);
        assertThat(user.getEmail()).isEqualTo(new Email("stored@x.com"));
        assertThat(user.getPassword()).isEqualTo(new HashedPassword("$2a$12$hash"));
        assertThat(user.getInstitutionId()).isEqualTo(institution);
        assertThat(user.isActive()).isFalse();
    }
}
