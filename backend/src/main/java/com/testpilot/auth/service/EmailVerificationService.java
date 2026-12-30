package com.testpilot.auth.service;

import com.testpilot.common.exception.ErrorCode;
import com.testpilot.common.exception.UnauthorizedException;
import com.testpilot.config.AppMailProperties;
import com.testpilot.security.TokenHasher;
import com.testpilot.user.entity.EmailVerificationToken;
import com.testpilot.user.entity.User;
import com.testpilot.user.repository.EmailVerificationTokenRepository;
import com.testpilot.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final AppMailProperties mailProperties;
    private final Optional<JavaMailSender> mailSender;

    public EmailVerificationService(
            EmailVerificationTokenRepository tokenRepository,
            UserRepository userRepository,
            AppMailProperties mailProperties,
            Optional<JavaMailSender> mailSender
    ) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.mailProperties = mailProperties;
        this.mailSender = mailSender;
    }

    @Transactional
    public void sendVerificationEmail(User user) {
        if (user.isEmailVerified()) {
            return;
        }
        Instant now = Instant.now();
        tokenRepository.invalidateAllByUserId(user.getId(), now);

        String rawToken = TokenHasher.generateOpaqueToken();
        String tokenHash = TokenHasher.sha256Hex(rawToken);
        String otpCode = generateSixDigitCode();
        String otpHash = TokenHasher.sha256Hex(otpCode);
        Instant expiresAt = now.plus(mailProperties.verificationExpirationHours(), ChronoUnit.HOURS);

        tokenRepository.save(new EmailVerificationToken(user, tokenHash, otpHash, expiresAt));

        String verifyUrl = mailProperties.frontendBaseUrl().replaceAll("/+$", "")
                + "/verify-email?token=" + rawToken;

        if (!mailProperties.enabled() || mailSender.isEmpty()) {
            log.info("Mail delivery disabled; generated email verification OTP/link for user '{}'", user.getUsername());
            return;
        }

        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(mailProperties.from());
            msg.setTo(user.getEmail());
            msg.setSubject("Your TestPilot verification code: " + otpCode);
            msg.setText("""
                    Hello %s,

                    Your 6-digit TestPilot verification code is:

                        %s

                    Enter this code on the sign-in screen, or verify directly using the link below:

                    %s

                    This code expires in %d hours. If you did not request this, you can safely ignore this email.
                    """.formatted(user.getFullName(), otpCode, verifyUrl, mailProperties.verificationExpirationHours()));
            mailSender.get().send(msg);
            log.info("Sent verification email with OTP to user '{}'", user.getUsername());
        } catch (MailException ex) {
            log.warn("Failed to deliver verification email to '{}': {}", user.getEmail(), ex.getMessage());
        }
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public User verifyEmail(String rawToken) {
        Instant now = Instant.now();
        String hash = TokenHasher.sha256Hex(rawToken.trim());
        EmailVerificationToken token = tokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Invalid verification token"));

        if (token.isUsed()) {
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Verification token has already been used");
        }
        if (token.isExpired(now)) {
            token.markUsed(now);
            tokenRepository.save(token);
            throw new UnauthorizedException(ErrorCode.TOKEN_EXPIRED, "Verification token has expired");
        }

        token.markUsed(now);
        tokenRepository.save(token);

        User user = token.getUser();
        user.markEmailVerified(now);
        return userRepository.save(user);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public User verifyOtp(User user, String rawCode) {
        if (user.isEmailVerified()) {
            return user;
        }
        Instant now = Instant.now();
        EmailVerificationToken token = tokenRepository
                .findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new UnauthorizedException(
                        ErrorCode.TOKEN_INVALID,
                        "No active verification code found. Please request a new code."
                ));

        if (token.isExpired(now)) {
            token.markUsed(now);
            tokenRepository.save(token);
            throw new UnauthorizedException(ErrorCode.TOKEN_EXPIRED, "Verification code has expired. Please request a new code.");
        }

        if (token.getOtpHash() == null) {
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Please request a new 6-digit verification code.");
        }

        String submittedHash = TokenHasher.sha256Hex(rawCode.trim());
        boolean matches = MessageDigest.isEqual(
                token.getOtpHash().getBytes(StandardCharsets.UTF_8),
                submittedHash.getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Invalid verification code");
        }

        token.markUsed(now);
        tokenRepository.save(token);

        user.markEmailVerified(now);
        return userRepository.save(user);
    }

    private String generateSixDigitCode() {
        return String.valueOf(100000 + SECURE_RANDOM.nextInt(900000));
    }
}
