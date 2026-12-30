package com.testpilot.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.mail")
public record AppMailProperties(
        boolean enabled,
        boolean requireVerification,
        @NotBlank
        String from,
        @NotBlank
        String frontendBaseUrl,
        @Min(1)
        long verificationExpirationHours
) {
}
