package com.testpilot.user.mapper;

import com.testpilot.user.dto.UserResponse;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(User user) {
        Set<RoleName> roles = user.getRoles().stream()
                .map(role -> role.getName())
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getFullName(),
                user.isEnabled(),
                user.isEmailVerified(),
                user.getEmailVerifiedAt(),
                roles,
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
