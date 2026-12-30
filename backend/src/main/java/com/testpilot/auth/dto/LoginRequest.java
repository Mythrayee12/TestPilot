package com.testpilot.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Email or username is required")
        @Size(max = 255)
        String identifier,

        @NotBlank(message = "Password is required")
        @Size(max = 128)
        String password
) {
}
