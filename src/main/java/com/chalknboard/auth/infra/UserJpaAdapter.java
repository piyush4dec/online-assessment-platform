package com.chalknboard.auth.infra;

import com.chalknboard.shared.domain.Email;
import com.chalknboard.auth.domain.User;
import com.chalknboard.auth.domain.UserRepository;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the user repository port. Operates on entities, returns domain. */
class UserJpaAdapter implements UserRepository {

    private final UserJpaRepository jpa;

    UserJpaAdapter(UserJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<User> findByEmailAndInstitution(Email email, UUID institutionId) {
        return jpa.findByEmailAndInstitutionId(email.value(), institutionId).map(UserMapper::toDomain);
    }

    @Override
    public Optional<User> findById(UUID id) {
        return jpa.findById(id).map(UserMapper::toDomain);
    }

    @Override
    public User save(User user) {
        UserEntity saved = jpa.save(UserMapper.toEntity(user));
        return UserMapper.toDomain(saved);
    }
}
