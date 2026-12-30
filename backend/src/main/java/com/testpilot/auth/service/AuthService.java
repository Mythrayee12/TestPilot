package com.testpilot.auth.service;

import com.testpilot.audit.service.AuditService;
import com.testpilot.auth.dto.AuthResponse;
import com.testpilot.auth.dto.LoginRequest;
import com.testpilot.auth.dto.RegisterRequest;
import com.testpilot.auth.dto.VerifyLoginOtpRequest;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ForbiddenOperationException;
import com.testpilot.common.exception.ResourceNotFoundException;
import com.testpilot.common.exception.UnauthorizedException;
import com.testpilot.config.AppMailProperties;
import com.testpilot.security.JwtService;
import com.testpilot.security.TokenHasher;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.dto.UserResponse;
import com.testpilot.user.entity.RefreshToken;
import com.testpilot.user.entity.Role;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import com.testpilot.user.mapper.UserMapper;
import com.testpilot.user.repository.RefreshTokenRepository;
import com.testpilot.user.repository.RoleRepository;
import com.testpilot.user.repository.UserRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final EmailVerificationService emailVerificationService;
    private final AppMailProperties mailProperties;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AuditService auditService,
            EmailVerificationService emailVerificationService,
            AppMailProperties mailProperties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.emailVerificationService = emailVerificationService;
        this.mailProperties = mailProperties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        RoleName targetRole = request.role() == null ? RoleName.QA_ENGINEER : request.role();
        if (targetRole == RoleName.ADMIN) {
            throw new ForbiddenOperationException("ADMIN role cannot be self-assigned during registration");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String normalizedUsername = request.username().trim();

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new ConflictException("An account with this username already exists");
        }

        Role role = roleRepository.findByName(targetRole)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + targetRole));

        User user = new User(
                normalizedEmail,
                normalizedUsername,
                passwordEncoder.encode(request.password()),
                request.fullName().trim()
        );
        user.replaceRoles(Set.of(role));
        User saved = userRepository.save(user);

        auditService.record(
                null,
                saved.getId(),
                "USER_REGISTERED",
                "USER",
                saved.getId().toString(),
                Map.of("role", targetRole.name())
        );
        emailVerificationService.sendVerificationEmail(saved);
        log.info("Registered new user '{}' with role {}", saved.getUsername(), targetRole);

        if (mailProperties.requireVerification()) {
            return AuthResponse.verificationRequired(UserMapper.toResponse(saved));
        }

        return issueTokens(saved);
    }

    @Transactional(noRollbackFor = ForbiddenOperationException.class)
    public AuthResponse login(LoginRequest request) {
        User user = authenticateCredentials(request.identifier(), request.password());

        if (mailProperties.requireVerification() && !user.isEmailVerified()) {
            emailVerificationService.sendVerificationEmail(user);
            throw new ForbiddenOperationException(
                    ErrorCode.EMAIL_NOT_VERIFIED,
                    "Please verify your email using the 6-digit code sent to " + user.getEmail()
            );
        }

        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        auditService.record(null, user.getId(), "USER_LOGIN", "USER", user.getId().toString(), Map.of());
        return issueTokens(user);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse verifyLoginOtp(VerifyLoginOtpRequest request) {
        User user = authenticateCredentials(request.identifier(), request.password());
        User verified = emailVerificationService.verifyOtp(user, request.code());
        verified.setLastLoginAt(Instant.now());
        userRepository.save(verified);

        auditService.record(
                null,
                verified.getId(),
                "USER_EMAIL_VERIFIED",
                "USER",
                verified.getId().toString(),
                Map.of("method", "OTP")
        );
        auditService.record(null, verified.getId(), "USER_LOGIN", "USER", verified.getId().toString(), Map.of());
        return issueTokens(verified);
    }

    @Transactional
    public void resendLoginOtp(LoginRequest request) {
        User user = authenticateCredentials(request.identifier(), request.password());
        if (!user.isEmailVerified()) {
            emailVerificationService.sendVerificationEmail(user);
        }
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(String rawRefreshToken) {
        Instant now = Instant.now();
        String hash = TokenHasher.sha256Hex(rawRefreshToken);

        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Invalid refresh token"));

        User user = existing.getUser();

        // Reuse detection: presenting an already-rotated token revokes all active sessions for safety.
        if (existing.isRevoked()) {
            log.warn("Refresh token reuse detected for user {}; revoking all active tokens", user.getId());
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Refresh token has already been used or revoked");
        }

        if (existing.isExpired(now)) {
            existing.revoke(now, null);
            refreshTokenRepository.save(existing);
            throw new UnauthorizedException(ErrorCode.TOKEN_EXPIRED, "Refresh token has expired");
        }

        if (!user.isEnabled()) {
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
            throw new UnauthorizedException(ErrorCode.ACCOUNT_DISABLED, "User account is disabled");
        }

        String newRawRefresh = TokenHasher.generateOpaqueToken();
        RefreshToken replacement = refreshTokenRepository.save(new RefreshToken(
                user,
                TokenHasher.sha256Hex(newRawRefresh),
                now.plusSeconds(jwtService.getRefreshExpirationSeconds())
        ));
        existing.revoke(now, replacement.getId());
        refreshTokenRepository.save(existing);

        String accessToken = jwtService.generateAccessToken(UserPrincipal.from(user));
        return AuthResponse.bearer(
                accessToken,
                jwtService.getAccessExpirationSeconds(),
                newRawRefresh,
                jwtService.getRefreshExpirationSeconds(),
                UserMapper.toResponse(user)
        );
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        String hash = TokenHasher.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.revoke(Instant.now(), null);
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(UUID userId) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        return UserMapper.toResponse(user);
    }

    private User authenticateCredentials(String rawIdentifier, String password) {
        String identifier = rawIdentifier.trim();
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(identifier, password)
            );
        } catch (DisabledException ex) {
            throw new UnauthorizedException(ErrorCode.ACCOUNT_DISABLED, "User account is disabled");
        } catch (BadCredentialsException ex) {
            throw new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS, "Invalid email/username or password");
        }

        return userRepository.findByEmailOrUsernameIgnoreCaseWithRoles(identifier)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS, "Invalid email/username or password"));
    }

    private AuthResponse issueTokens(User user) {
        Instant now = Instant.now();
        String rawRefreshToken = TokenHasher.generateOpaqueToken();
        refreshTokenRepository.save(new RefreshToken(
                user,
                TokenHasher.sha256Hex(rawRefreshToken),
                now.plusSeconds(jwtService.getRefreshExpirationSeconds())
        ));

        String accessToken = jwtService.generateAccessToken(UserPrincipal.from(user));
        return AuthResponse.bearer(
                accessToken,
                jwtService.getAccessExpirationSeconds(),
                rawRefreshToken,
                jwtService.getRefreshExpirationSeconds(),
                UserMapper.toResponse(user)
        );
    }
}
