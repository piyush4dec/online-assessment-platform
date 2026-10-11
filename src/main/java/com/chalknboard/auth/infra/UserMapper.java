package com.chalknboard.auth.infra;

import com.chalknboard.auth.domain.HashedPassword;
import com.chalknboard.auth.domain.User;
import com.chalknboard.shared.domain.Email;

/** Translates between the pure {@link User} aggregate and its persistence entity. */
final class UserMapper {

    private UserMapper() {
    }

    static User toDomain(UserEntity entity) {
        return User.reconstitute(
                entity.getId(),
                new Email(entity.getEmail()),
                new HashedPassword(entity.getPasswordHash()),
                entity.getInstitutionId(),
                entity.getRole(),
                entity.getStatus(),
                entity.getCreatedAt());
    }

    static UserEntity toEntity(User user) {
        return new UserEntity(
                user.getId(),
                user.getEmail().value(),
                user.getPassword().hash(),
                user.getInstitutionId(),
                user.getRole(),
                user.getStatus(),
                user.getCreatedAt());
    }
}
