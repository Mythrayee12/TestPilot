package com.testpilot.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Fail-fast validated JWT configuration sourced from environment variables.
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank(message = "JWT_SECRET must be configured")
        @Size(min = 32, message = "JWT_SECRET must be at least 32 characters (256 bits) long")
        String secret,

        @NotBlank
        String issuer,

        @Min(60)
        long accessExpirationSeconds,

        @Min(300)
        long refreshExpirationSeconds
) {
}
