package com.testpilot.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.testpilot.config.JwtProperties;
import com.testpilot.user.entity.RoleName;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-at-least-32-bytes-long-123456";
    private static final String ISSUER = "testpilot-api-test";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-29T10:00:00Z");

    private final JwtProperties properties = new JwtProperties(SECRET, ISSUER, 900, 604800);
    private final UserPrincipal principal = new UserPrincipal(
            UUID.randomUUID(),
            "qa@testpilot.local",
            "qa_user",
            "hashed",
            true,
            Set.of(RoleName.QA_ENGINEER)
    );

    @Test
    void generateAndParseAccessToken_roundTripsClaims() {
        JwtService jwtService = new JwtService(properties, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));

        String token = jwtService.generateAccessToken(principal);
        JwtService.ParsedToken parsed = jwtService.parseAccessToken(token);

        assertThat(parsed.userId()).isEqualTo(principal.getId());
        assertThat(parsed.email()).isEqualTo("qa@testpilot.local");
        assertThat(parsed.username()).isEqualTo("qa_user");
        assertThat(parsed.roles()).containsExactly(RoleName.QA_ENGINEER);
        assertThat(parsed.expiresAt()).isEqualTo(FIXED_NOW.plusSeconds(900));
    }

    @Test
    void parseAccessToken_throwsExpiredJwtExceptionWhenExpired() {
        JwtService issuer = new JwtService(properties, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
        JwtService verifier = new JwtService(properties, Clock.fixed(FIXED_NOW.plusSeconds(901), ZoneOffset.UTC));

        String token = issuer.generateAccessToken(principal);

        assertThatThrownBy(() -> verifier.parseAccessToken(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void parseAccessToken_rejectsTamperedToken() {
        JwtService jwtService = new JwtService(properties, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
        String token = jwtService.generateAccessToken(principal);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("aa") ? "bb" : "aa");

        assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void parseAccessToken_rejectsWrongIssuer() {
        JwtService issuer = new JwtService(
                new JwtProperties(SECRET, "other-issuer", 900, 604800),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
        JwtService verifier = new JwtService(properties, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));

        String token = issuer.generateAccessToken(principal);

        assertThatThrownBy(() -> verifier.parseAccessToken(token))
                .isInstanceOf(JwtException.class);
    }
}
