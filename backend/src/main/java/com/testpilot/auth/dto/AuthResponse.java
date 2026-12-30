package com.testpilot.auth.dto;

import com.testpilot.user.dto.UserResponse;

public record AuthResponse(
        String tokenType,
        String accessToken,
        long expiresInSeconds,
        String refreshToken,
        long refreshExpiresInSeconds,
        boolean verificationRequired,
        UserResponse user
) {
    public static AuthResponse bearer(
            String accessToken,
            long expiresInSeconds,
            String refreshToken,
            long refreshExpiresInSeconds,
            UserResponse user
    ) {
        return new AuthResponse(
                "Bearer",
                accessToken,
                expiresInSeconds,
                refreshToken,
                refreshExpiresInSeconds,
                false,
                user
        );
    }

    public static AuthResponse verificationRequired(UserResponse user) {
        return new AuthResponse("Bearer", null, 0, null, 0, true, user);
    }
}
