package com.testpilot.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.testpilot.audit.service.AuditService;
import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.UnauthorizedException;
import com.testpilot.config.AppMailProperties;
import com.testpilot.security.TokenHasher;
import com.testpilot.user.entity.PasswordResetToken;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.PasswordResetTokenRepository;
import com.testpilot.user.repository.RefreshTokenRepository;
import com.testpilot.user.repository.UserRepository;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordResetTokenRepository tokenRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditService auditService;
    @Mock
    private JavaMailSender mailSender;

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        AppMailProperties props = new AppMailProperties(true, true, "no-reply@testpilot.local", "http://localhost:3000", 24);
        service = new PasswordResetService(
                userRepository, tokenRepository, refreshTokenRepository,
                passwordEncoder, auditService, props, Optional.of(mailSender)
        );
    }

    @Test
    void requestReset_unknownEmailSilentlySkipsSending() {
        when(userRepository.findByEmailIgnoreCaseWithRoles("missing@testpilot.local"))
                .thenReturn(Optional.empty());

        service.requestReset("missing@testpilot.local");

        verify(tokenRepository, never()).save(any());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void requestReset_validUserInvalidatesOldTokensAndDispatchesMail() {
        User user = withId(new User("qa@testpilot.local", "qa", "old-hash", "QA User"));
        when(userRepository.findByEmailIgnoreCaseWithRoles("qa@testpilot.local"))
                .thenReturn(Optional.of(user));

        service.requestReset("QA@TestPilot.local");

        verify(tokenRepository).invalidateAllByUserId(eq(user.getId()), any(Instant.class));
        verify(tokenRepository).save(any(PasswordResetToken.class));
        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void resetPassword_updatesHashRevokesAllSessionsAndMarksTokenUsed() {
        User user = withId(new User("qa@testpilot.local", "qa", "old-hash", "QA User"));
        String raw = "valid-reset-token";
        PasswordResetToken token = new PasswordResetToken(
                user, TokenHasher.sha256Hex(raw), Instant.now().plusSeconds(3600)
        );
        when(tokenRepository.findByTokenHash(TokenHasher.sha256Hex(raw))).thenReturn(Optional.of(token));
        when(passwordEncoder.encode("NewStrongPass1!")).thenReturn("new-bcrypt-hash");

        service.resetPassword(raw, "NewStrongPass1!");

        assertThat(user.getPasswordHash()).isEqualTo("new-bcrypt-hash");
        assertThat(token.isUsed()).isTrue();
        verify(refreshTokenRepository).revokeAllActiveByUserId(eq(user.getId()), any(Instant.class));
        verify(auditService).record(any(), eq(user.getId()), eq("USER_PASSWORD_RESET"), eq("USER"), any(), any());
    }

    @Test
    void resetPassword_rejectsExpiredTokenAndMarksUsed() {
        User user = withId(new User("qa@testpilot.local", "qa", "old-hash", "QA User"));
        String raw = "expired-reset-token";
        PasswordResetToken token = new PasswordResetToken(
                user, TokenHasher.sha256Hex(raw), Instant.now().minusSeconds(10)
        );
        when(tokenRepository.findByTokenHash(TokenHasher.sha256Hex(raw))).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.resetPassword(raw, "NewStrongPass1!"))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_EXPIRED);
        assertThat(token.isUsed()).isTrue();
        verify(passwordEncoder, never()).encode(any());
    }

    private User withId(User user) {
        try {
            Field f = User.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(user, UUID.randomUUID());
            return user;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
