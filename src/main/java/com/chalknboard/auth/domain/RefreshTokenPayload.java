package com.chalknboard.auth.domain;

import com.chalknboard.shared.domain.UserRole;
import java.util.UUID;

public record RefreshTokenPayload(UUID userId, UserRole role, UUID institutionId) {
}
