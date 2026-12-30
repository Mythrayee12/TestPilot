package com.testpilot.auth.controller;

import com.testpilot.auth.dto.AuthResponse;
import com.testpilot.auth.dto.ForgotPasswordRequest;
import com.testpilot.auth.dto.LoginRequest;
import com.testpilot.auth.dto.RefreshTokenRequest;
import com.testpilot.auth.dto.RegisterRequest;
import com.testpilot.auth.dto.ResetPasswordRequest;
import com.testpilot.auth.dto.VerifyEmailRequest;
import com.testpilot.auth.dto.VerifyLoginOtpRequest;
import com.testpilot.auth.service.AuthService;
import com.testpilot.auth.service.EmailVerificationService;
import com.testpilot.auth.service.PasswordResetService;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.dto.UserResponse;
import com.testpilot.user.mapper.UserMapper;
import com.testpilot.user.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, login, token rotation, logout, and current session")
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;
    private final UserRepository userRepository;

    public AuthController(
            AuthService authService,
            EmailVerificationService emailVerificationService,
            PasswordResetService passwordResetService,
            UserRepository userRepository
    ) {
        this.authService = authService;
        this.emailVerificationService = emailVerificationService;
        this.passwordResetService = passwordResetService;
        this.userRepository = userRepository;
    }

    @PostMapping("/register")
    @SecurityRequirements
    @Operation(summary = "Register a new user account", description = "Defaults to QA_ENGINEER; ADMIN cannot be self-assigned.")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Authenticate with email or username and password")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Rotate refresh token and issue a new access token")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @SecurityRequirements
    @Operation(summary = "Revoke a refresh token")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user profile")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(authService.currentUser(principal.getId()));
    }

    @PostMapping("/verify-login-otp")
    @SecurityRequirements
    @Operation(summary = "Verify an unverified account with its 6-digit OTP code during login and issue tokens")
    public ResponseEntity<AuthResponse> verifyLoginOtp(@Valid @RequestBody VerifyLoginOtpRequest request) {
        return ResponseEntity.ok(authService.verifyLoginOtp(request));
    }

    @PostMapping("/resend-login-otp")
    @SecurityRequirements
    @Operation(summary = "Resend a 6-digit verification OTP code after validating user credentials")
    public ResponseEntity<Void> resendLoginOtp(@Valid @RequestBody LoginRequest request) {
        authService.resendLoginOtp(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    @SecurityRequirements
    @Operation(summary = "Request a password reset link (always returns 204 to prevent email enumeration)")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    @SecurityRequirements
    @Operation(summary = "Reset password using a single-use reset token and revoke all active sessions")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verify-email")
    @SecurityRequirements
    @Operation(summary = "Verify a user's email address using a single-use token")
    public ResponseEntity<UserResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return ResponseEntity.ok(UserMapper.toResponse(emailVerificationService.verifyEmail(request.token())));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Send a fresh email verification link to the current user")
    public ResponseEntity<Void> resendVerification(@AuthenticationPrincipal UserPrincipal principal) {
        userRepository.findByIdWithRoles(principal.getId())
                .ifPresent(emailVerificationService::sendVerificationEmail);
        return ResponseEntity.noContent().build();
    }
}
