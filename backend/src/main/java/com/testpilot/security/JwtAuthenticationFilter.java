package com.testpilot.security;

import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.web.RequestIdFilter;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Extracts and validates Bearer JWT tokens and populates the Spring SecurityContext.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";
    public static final String ATTR_AUTH_ERROR_CODE = "testpilot.auth.errorCode";
    public static final String ATTR_AUTH_ERROR_MESSAGE = "testpilot.auth.errorMessage";

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    public JwtAuthenticationFilter(JwtService jwtService, CustomUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            setAuthError(request, ErrorCode.TOKEN_INVALID, "Authorization Bearer token is empty");
            filterChain.doFilter(request, response);
            return;
        }

        try {
            JwtService.ParsedToken parsed = jwtService.parseAccessToken(token);
            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                UserPrincipal principal = (UserPrincipal) userDetailsService.loadUserByUsername(parsed.username());
                if (!principal.isEnabled()) {
                    setAuthError(request, ErrorCode.ACCOUNT_DISABLED, "User account is disabled");
                } else {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    MDC.put(RequestIdFilter.MDC_USER_ID, principal.getId().toString());
                }
            }
        } catch (ExpiredJwtException ex) {
            log.debug("Expired JWT rejected on {}", request.getRequestURI());
            setAuthError(request, ErrorCode.TOKEN_EXPIRED, "Authentication token has expired");
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Invalid JWT rejected on {}: {}", request.getRequestURI(), ex.getMessage());
            setAuthError(request, ErrorCode.TOKEN_INVALID, "Authentication token is invalid");
        }

        filterChain.doFilter(request, response);
    }

    private void setAuthError(HttpServletRequest request, ErrorCode code, String message) {
        request.setAttribute(ATTR_AUTH_ERROR_CODE, code);
        request.setAttribute(ATTR_AUTH_ERROR_MESSAGE, message);
    }
}
