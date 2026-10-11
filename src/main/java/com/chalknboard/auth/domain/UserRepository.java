package com.chalknboard.auth.domain;

import com.chalknboard.shared.domain.Email;
import java.util.Optional;
import java.util.UUID;

/** Outbound port for admin user persistence. */
public interface UserRepository {

    Optional<User> findByEmailAndInstitution(Email email, UUID institutionId);

    Optional<User> findById(UUID id);

    User save(User user);
}
