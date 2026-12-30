package com.testpilot.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.common.dto.ApiError;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        ErrorCode code = (ErrorCode) request.getAttribute(JwtAuthenticationFilter.ATTR_AUTH_ERROR_CODE);
        String message = (String) request.getAttribute(JwtAuthenticationFilter.ATTR_AUTH_ERROR_MESSAGE);
        if (code == null) {
            code = ErrorCode.UNAUTHORIZED;
        }
        if (message == null) {
            message = "Authentication required to access this resource";
        }

        ApiError body = new ApiError(
                Instant.now(),
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                code.name(),
                message,
                request.getRequestURI(),
                MDC.get(RequestIdFilter.MDC_REQUEST_ID),
                List.of()
        );

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
