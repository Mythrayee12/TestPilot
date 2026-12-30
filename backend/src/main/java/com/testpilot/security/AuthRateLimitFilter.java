package com.testpilot.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.common.dto.ApiError;
import com.testpilot.common.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Lightweight fixed-window per-IP rate limiter for public auth endpoints.
 * Protects login, OTP verification, registration, and password reset from brute force/spam
 * without requiring external Redis infrastructure.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;

    private static final Map<String, Integer> LIMITS = Map.of(
            "/api/v1/auth/login", 20,
            "/api/v1/auth/register", 10,
            "/api/v1/auth/verify-login-otp", 10,
            "/api/v1/auth/resend-login-otp", 5,
            "/api/v1/auth/forgot-password", 5,
            "/api/v1/auth/reset-password", 10
    );

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public AuthRateLimitFilter(
            ObjectMapper objectMapper,
            @Value("${app.rate-limit.enabled:true}") boolean enabled
    ) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!enabled || !"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        Integer limit = LIMITS.get(path);
        if (limit == null) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = System.currentTimeMillis();
        String key = clientIp(request) + ":" + path;
        Bucket bucket = buckets.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStartMs >= WINDOW_MS) {
                return new Bucket(now);
            }
            return existing;
        });

        int count = bucket.count.incrementAndGet();
        if (count > limit) {
            long retryAfterSeconds = Math.max(1, (WINDOW_MS - (now - bucket.windowStartMs)) / 1000);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ApiError error = new ApiError(
                    Instant.now(),
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                    ErrorCode.TOO_MANY_REQUESTS.name(),
                    "Too many requests. Please try again in " + retryAfterSeconds + " seconds.",
                    path,
                    response.getHeader("X-Request-Id"),
                    List.of()
            );
            objectMapper.writeValue(response.getOutputStream(), error);
            return;
        }

        // Light opportunistic cleanup so the map stays bounded.
        if (buckets.size() > 5_000) {
            buckets.entrySet().removeIf(e -> now - e.getValue().windowStartMs >= WINDOW_MS * 2);
        }

        filterChain.doFilter(request, response);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static final class Bucket {
        final long windowStartMs;
        final AtomicInteger count = new AtomicInteger(0);

        Bucket(long windowStartMs) {
            this.windowStartMs = windowStartMs;
        }
    }
}
