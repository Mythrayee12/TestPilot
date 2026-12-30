package com.testpilot.security;

import com.testpilot.config.JwtProperties;
import com.testpilot.user.entity.RoleName;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Signs and verifies stateless HMAC-SHA256 JWT access tokens.
 */
@Service
public class JwtService {

    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLES = "roles";

    private final JwtProperties properties;
    private final SecretKey signingKey;
    private final Clock clock;

    @Autowired
    public JwtService(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    public JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.signingKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    public String generateAccessToken(UserPrincipal principal) {
        Instant now = clock.instant();
        Instant expiresAt = now.plusSeconds(properties.accessExpirationSeconds());
        List<String> roles = principal.getRoles().stream().map(Enum::name).sorted().toList();

        return Jwts.builder()
                .issuer(properties.issuer())
                .subject(principal.getId().toString())
                .claim(CLAIM_EMAIL, principal.getEmail())
                .claim(CLAIM_USERNAME, principal.getUsername())
                .claim(CLAIM_ROLES, roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public long getAccessExpirationSeconds() {
        return properties.accessExpirationSeconds();
    }

    public long getRefreshExpirationSeconds() {
        return properties.refreshExpirationSeconds();
    }

    /**
     * Parses and validates signature, issuer, and expiry of an access token.
     *
     * @throws ExpiredJwtException if the token is expired
     * @throws JwtException        if the token is malformed, tampered, or issued by another issuer
     */
    public ParsedToken parseAccessToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(properties.issuer())
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        String email = claims.get(CLAIM_EMAIL, String.class);
        String username = claims.get(CLAIM_USERNAME, String.class);

        @SuppressWarnings("unchecked")
        List<String> roleStrings = claims.get(CLAIM_ROLES, List.class);
        Set<RoleName> roles = roleStrings == null
                ? Set.of()
                : roleStrings.stream().map(RoleName::valueOf).collect(Collectors.toUnmodifiableSet());

        return new ParsedToken(userId, email, username, roles, claims.getExpiration().toInstant());
    }

    public record ParsedToken(
            UUID userId,
            String email,
            String username,
            Set<RoleName> roles,
            Instant expiresAt
    ) {
    }
}
