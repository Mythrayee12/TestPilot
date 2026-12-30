package com.testpilot.user.dto;

import com.testpilot.user.entity.RoleName;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String username,
        String fullName,
        boolean enabled,
        boolean emailVerified,
        Instant emailVerifiedAt,
        Set<RoleName> roles,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt
) {
}
