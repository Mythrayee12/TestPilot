package com.testpilot.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.UnauthorizedException;
import com.testpilot.config.AppMailProperties;
import com.testpilot.security.TokenHasher;
import com.testpilot.user.entity.EmailVerificationToken;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.EmailVerificationTokenRepository;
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

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    @Mock
    private EmailVerificationTokenRepository tokenRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private JavaMailSender mailSender;

    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        AppMailProperties props = new AppMailProperties(true, true, "no-reply@testpilot.local", "http://localhost:3000", 24);
        service = new EmailVerificationService(tokenRepository, userRepository, props, Optional.of(mailSender));
    }

    @Test
    void sendVerificationEmail_invalidatesOldTokensAndDispatchesMail() {
        User user = withId(new User("qa@testpilot.local", "qa", "hash", "QA User"));

        service.sendVerificationEmail(user);

        verify(tokenRepository).invalidateAllByUserId(eq(user.getId()), any(Instant.class));
        verify(tokenRepository).save(any(EmailVerificationToken.class));
        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void verifyEmail_marksUserVerifiedAndTokenUsed() {
        User user = withId(new User("qa@testpilot.local", "qa", "hash", "QA User"));
        String raw = "valid-verify-token";
        EmailVerificationToken token = new EmailVerificationToken(
                user, TokenHasher.sha256Hex(raw), Instant.now().plusSeconds(3600)
        );
        when(tokenRepository.findByTokenHash(TokenHasher.sha256Hex(raw))).thenReturn(Optional.of(token));
        when(userRepository.save(user)).thenReturn(user);

        User verified = service.verifyEmail(raw);

        assertThat(verified.isEmailVerified()).isTrue();
        assertThat(verified.getEmailVerifiedAt()).isNotNull();
        assertThat(token.isUsed()).isTrue();
    }

    @Test
    void verifyEmail_rejectsAlreadyUsedToken() {
        User user = withId(new User("qa@testpilot.local", "qa", "hash", "QA User"));
        String raw = "used-token";
        EmailVerificationToken token = new EmailVerificationToken(
                user, TokenHasher.sha256Hex(raw), Instant.now().plusSeconds(3600)
        );
        token.markUsed(Instant.now().minusSeconds(30));
        when(tokenRepository.findByTokenHash(TokenHasher.sha256Hex(raw))).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.verifyEmail(raw))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_INVALID);
    }

    @Test
    void verifyEmail_rejectsExpiredToken() {
        User user = withId(new User("qa@testpilot.local", "qa", "hash", "QA User"));
        String raw = "expired-token";
        EmailVerificationToken token = new EmailVerificationToken(
                user, TokenHasher.sha256Hex(raw), Instant.now().minusSeconds(10)
        );
        when(tokenRepository.findByTokenHash(TokenHasher.sha256Hex(raw))).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.verifyEmail(raw))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_EXPIRED);
        assertThat(token.isUsed()).isTrue();
    }

    @Test
    void verifyOtp_acceptsMatchingSixDigitCodeAndMarksVerified() {
        User user = withId(new User("qa@testpilot.local", "qa", "hash", "QA User"));
        EmailVerificationToken token = new EmailVerificationToken(
                user,
                TokenHasher.sha256Hex("link-token"),
                TokenHasher.sha256Hex("482913"),
                Instant.now().plusSeconds(3600)
        );
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));
        when(userRepository.save(user)).thenReturn(user);

        User verified = service.verifyOtp(user, "482913");

        assertThat(verified.isEmailVerified()).isTrue();
        assertThat(token.isUsed()).isTrue();
    }

    @Test
    void verifyOtp_rejectsWrongCodeWithoutMarkingTokenUsed() {
        User user = withId(new User("qa@testpilot.local", "qa", "hash", "QA User"));
        EmailVerificationToken token = new EmailVerificationToken(
                user,
                TokenHasher.sha256Hex("link-token"),
                TokenHasher.sha256Hex("482913"),
                Instant.now().plusSeconds(3600)
        );
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.verifyOtp(user, "999999"))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_INVALID);
        assertThat(token.isUsed()).isFalse();
        assertThat(user.isEmailVerified()).isFalse();
    }

    @Test
    void verifyOtp_rejectsExpiredCodeAndMarksTokenUsed() {
        User user = withId(new User("qa@testpilot.local", "qa", "hash", "QA User"));
        EmailVerificationToken token = new EmailVerificationToken(
                user,
                TokenHasher.sha256Hex("link-token"),
                TokenHasher.sha256Hex("482913"),
                Instant.now().minusSeconds(10)
        );
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.verifyOtp(user, "482913"))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_EXPIRED);
        assertThat(token.isUsed()).isTrue();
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
