package com.testpilot.common.exception;

/**
 * Machine-readable error codes returned inside {@link com.testpilot.common.dto.ApiError}.
 */
public enum ErrorCode {
    VALIDATION_ERROR,
    MALFORMED_REQUEST,
    RESOURCE_NOT_FOUND,
    CONFLICT,
    OPTIMISTIC_LOCK_CONFLICT,
    BUSINESS_RULE_VIOLATION,
    UNAUTHORIZED,
    INVALID_CREDENTIALS,
    TOKEN_EXPIRED,
    TOKEN_INVALID,
    ACCOUNT_DISABLED,
    EMAIL_NOT_VERIFIED,
    TOO_MANY_REQUESTS,
    FORBIDDEN,
    INTERNAL_ERROR
}
