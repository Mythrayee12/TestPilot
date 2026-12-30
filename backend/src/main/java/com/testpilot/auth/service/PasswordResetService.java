package com.testpilot.auth.service;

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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final long EXPIRATION_HOURS = 1;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final AppMailProperties mailProperties;
    private final Optional<JavaMailSender> mailSender;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            AppMailProperties mailProperties,
            Optional<JavaMailSender> mailSender
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.mailProperties = mailProperties;
        this.mailSender = mailSender;
    }

    /**
     * Silently skips unknown emails so callers cannot enumerate registered accounts.
     */
    @Transactional
    public void requestReset(String rawEmail) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Optional<User> maybeUser = userRepository.findByEmailIgnoreCaseWithRoles(email);
        if (maybeUser.isEmpty()) {
            return;
        }
        User user = maybeUser.get();
        if (!user.isEnabled()) {
            return;
        }

        Instant now = Instant.now();
        tokenRepository.invalidateAllByUserId(user.getId(), now);

        String rawToken = TokenHasher.generateOpaqueToken();
        String hash = TokenHasher.sha256Hex(rawToken);
        tokenRepository.save(new PasswordResetToken(user, hash, now.plus(EXPIRATION_HOURS, ChronoUnit.HOURS)));

        String resetUrl = mailProperties.frontendBaseUrl().replaceAll("/+$", "")
                + "/reset-password?token=" + rawToken;

        if (!mailProperties.enabled() || mailSender.isEmpty()) {
            log.info("Mail delivery disabled; generated password reset token for user '{}'", user.getUsername());
            return;
        }

        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(mailProperties.from());
            msg.setTo(user.getEmail());
            msg.setSubject("Reset your TestPilot password");
            msg.setText("""
                    Hello %s,

                    A password reset was requested for your TestPilot account. Open the link below to set a new password:

                    %s

                    This link expires in %d hour. If you did not request this, you can safely ignore this email.
                    """.formatted(user.getFullName(), resetUrl, EXPIRATION_HOURS));
            mailSender.get().send(msg);
            log.info("Sent password reset email to user '{}'", user.getUsername());
        } catch (MailException ex) {
            log.warn("Failed to deliver password reset email to '{}': {}", user.getEmail(), ex.getMessage());
        }
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public void resetPassword(String rawToken, String newPassword) {
        Instant now = Instant.now();
        String hash = TokenHasher.sha256Hex(rawToken.trim());
        PasswordResetToken token = tokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Invalid password reset link"));

        if (token.isUsed()) {
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "This password reset link has already been used");
        }
        if (token.isExpired(now)) {
            token.markUsed(now);
            tokenRepository.save(token);
            throw new UnauthorizedException(ErrorCode.TOKEN_EXPIRED, "This password reset link has expired");
        }

        token.markUsed(now);
        tokenRepository.save(token);

        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Revoke all existing sessions so any compromised refresh tokens stop working immediately.
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);

        auditService.record(
                null,
                user.getId(),
                "USER_PASSWORD_RESET",
                "USER",
                user.getId().toString(),
                Map.of()
        );
        log.info("Password reset completed and active sessions revoked for user '{}'", user.getUsername());
    }
}
