package com.testpilot.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.testpilot.audit.service.AuditService;
import com.testpilot.auth.dto.AuthResponse;
import com.testpilot.auth.dto.LoginRequest;
import com.testpilot.auth.dto.RegisterRequest;
import com.testpilot.auth.dto.VerifyLoginOtpRequest;
import com.testpilot.common.exception.ConflictException;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.ForbiddenOperationException;
import com.testpilot.common.exception.UnauthorizedException;
import com.testpilot.config.AppMailProperties;
import com.testpilot.security.JwtService;
import com.testpilot.security.TokenHasher;
import com.testpilot.security.UserPrincipal;
import com.testpilot.user.entity.RefreshToken;
import com.testpilot.user.entity.Role;
import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.RefreshTokenRepository;
import com.testpilot.user.repository.RoleRepository;
import com.testpilot.user.repository.UserRepository;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuditService auditService;
    @Mock
    private EmailVerificationService emailVerificationService;
    @Mock
    private AppMailProperties mailProperties;

    @InjectMocks
    private AuthService authService;

    @Test
    void register_defaultsToQaEngineerAndReturnsTokens() {
        RegisterRequest request = new RegisterRequest("alice@test.local", "alice", "StrongPass1!", "Alice QA", null);
        Role qaRole = new Role(RoleName.QA_ENGINEER, "QA");

        when(userRepository.existsByEmailIgnoreCase("alice@test.local")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("alice")).thenReturn(false);
        when(roleRepository.findByName(RoleName.QA_ENGINEER)).thenReturn(Optional.of(qaRole));
        when(passwordEncoder.encode("StrongPass1!")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> assignId(inv.getArgument(0)));
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("access-jwt");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);
        when(jwtService.getRefreshExpirationSeconds()).thenReturn(604800L);

        AuthResponse response = authService.register(request);

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().roles()).containsExactly(RoleName.QA_ENGINEER);
        verify(refreshTokenRepository).save(any(RefreshToken.class));
        verify(auditService).record(any(), any(), eq("USER_REGISTERED"), eq("USER"), any(), any());
        verify(emailVerificationService).sendVerificationEmail(any(User.class));
    }

    @Test
    void register_whenVerificationRequired_omitsTokensAndFlagsVerification() {
        RegisterRequest request = new RegisterRequest("bob@test.local", "bob", "StrongPass1!", "Bob QA", null);
        Role qaRole = new Role(RoleName.QA_ENGINEER, "QA");

        when(mailProperties.requireVerification()).thenReturn(true);
        when(userRepository.existsByEmailIgnoreCase("bob@test.local")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("bob")).thenReturn(false);
        when(roleRepository.findByName(RoleName.QA_ENGINEER)).thenReturn(Optional.of(qaRole));
        when(passwordEncoder.encode("StrongPass1!")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> assignId(inv.getArgument(0)));

        AuthResponse response = authService.register(request);

        assertThat(response.verificationRequired()).isTrue();
        assertThat(response.accessToken()).isNull();
        assertThat(response.refreshToken()).isNull();
        verify(emailVerificationService).sendVerificationEmail(any(User.class));
    }

    @Test
    void login_unverifiedUserWhenRequired_sendsOtpAndThrowsEmailNotVerified() {
        User user = assignId(new User("bob@test.local", "bob", "hash", "Bob QA"));
        when(mailProperties.requireVerification()).thenReturn(true);
        when(userRepository.findByEmailOrUsernameIgnoreCaseWithRoles("bob@test.local"))
                .thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("bob@test.local", "StrongPass1!")))
                .isInstanceOf(ForbiddenOperationException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EMAIL_NOT_VERIFIED);
        verify(emailVerificationService).sendVerificationEmail(user);
    }

    @Test
    void verifyLoginOtp_verifiesUserAndIssuesTokens() {
        User user = assignId(new User("bob@test.local", "bob", "hash", "Bob QA"));
        user.replaceRoles(Set.of(new Role(RoleName.QA_ENGINEER, "QA")));
        when(userRepository.findByEmailOrUsernameIgnoreCaseWithRoles("bob@test.local"))
                .thenReturn(Optional.of(user));
        when(emailVerificationService.verifyOtp(user, "482913")).thenAnswer(inv -> {
            user.markEmailVerified(Instant.now());
            return user;
        });
        when(userRepository.save(user)).thenReturn(user);
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("access-jwt");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);
        when(jwtService.getRefreshExpirationSeconds()).thenReturn(604800L);

        AuthResponse response = authService.verifyLoginOtp(
                new VerifyLoginOtpRequest("bob@test.local", "StrongPass1!", "482913")
        );

        assertThat(response.verificationRequired()).isFalse();
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.user().emailVerified()).isTrue();
    }

    @Test
    void register_rejectsAdminSelfAssignment() {
        RegisterRequest request = new RegisterRequest(
                "evil@test.local", "evil", "StrongPass1!", "Evil User", RoleName.ADMIN
        );

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void register_rejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("dup@test.local", "dupuser", "StrongPass1!", "Dup User", null);
        when(userRepository.existsByEmailIgnoreCase("dup@test.local")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void register_rejectsDuplicateUsername() {
        RegisterRequest request = new RegisterRequest("new@test.local", "dupuser", "StrongPass1!", "Dup User", null);
        when(userRepository.existsByEmailIgnoreCase("new@test.local")).thenReturn(false);
        when(userRepository.existsByUsernameIgnoreCase("dupuser")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void login_mapsBadCredentialsToUnauthorized() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "wrong")))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void login_mapsDisabledAccountToUnauthorized() {
        when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("disabled"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "StrongPass1!")))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DISABLED);
    }

    @Test
    void refresh_rotatesValidTokenAndRevokesOld() {
        User user = assignId(new User("alice@test.local", "alice", "hash", "Alice"));
        user.replaceRoles(Set.of(new Role(RoleName.QA_ENGINEER, "QA")));
        String rawOld = "old-opaque-token";
        RefreshToken existing = new RefreshToken(user, TokenHasher.sha256Hex(rawOld), Instant.now().plusSeconds(3600));

        when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256Hex(rawOld))).thenReturn(Optional.of(existing));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> assignTokenId(inv.getArgument(0)));
        when(jwtService.generateAccessToken(any(UserPrincipal.class))).thenReturn("new-access-jwt");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);
        when(jwtService.getRefreshExpirationSeconds()).thenReturn(604800L);

        AuthResponse response = authService.refresh(rawOld);

        assertThat(response.accessToken()).isEqualTo("new-access-jwt");
        assertThat(response.refreshToken()).isNotEqualTo(rawOld);
        assertThat(existing.isRevoked()).isTrue();
        assertThat(existing.getReplacedByTokenId()).isNotNull();
    }

    @Test
    void refresh_revokesAllUserTokensOnReuseDetection() {
        User user = assignId(new User("alice@test.local", "alice", "hash", "Alice"));
        String rawReused = "reused-token";
        RefreshToken revoked = new RefreshToken(user, TokenHasher.sha256Hex(rawReused), Instant.now().plusSeconds(3600));
        revoked.revoke(Instant.now().minusSeconds(60), UUID.randomUUID());

        when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256Hex(rawReused))).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> authService.refresh(rawReused))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_INVALID);

        verify(refreshTokenRepository).revokeAllActiveByUserId(eq(user.getId()), any(Instant.class));
    }

    @Test
    void refresh_rejectsExpiredToken() {
        User user = assignId(new User("alice@test.local", "alice", "hash", "Alice"));
        String rawExpired = "expired-token";
        RefreshToken expired = new RefreshToken(user, TokenHasher.sha256Hex(rawExpired), Instant.now().minusSeconds(10));

        when(refreshTokenRepository.findByTokenHash(TokenHasher.sha256Hex(rawExpired))).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh(rawExpired))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_EXPIRED);
        assertThat(expired.isRevoked()).isTrue();
    }

    private User assignId(User user) {
        setField(user, "id", UUID.randomUUID());
        return user;
    }

    private RefreshToken assignTokenId(RefreshToken token) {
        if (token.getId() == null) {
            setField(token, "id", UUID.randomUUID());
        }
        return token;
    }

    private void setField(Object target, String name, Object value) {
        try {
            Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
