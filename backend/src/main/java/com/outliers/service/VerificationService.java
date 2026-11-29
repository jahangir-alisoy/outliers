package com.outliers.service;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.TooManyRequestsException;
import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import com.outliers.util.enums.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Service
public class VerificationService {
    private static final Logger log = LoggerFactory.getLogger(VerificationService.class);
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_AFTER = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    public record Sent(Instant sentAt, Instant expiresAt, boolean emailed) {}

    private final SecureRandom random = new SecureRandom();
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Notifier notifier;
    private final EmailService mail;

    public VerificationService(UserRepository users, PasswordEncoder encoder, Notifier notifier, EmailService mail) {
        this.users = users;
        this.encoder = encoder;
        this.notifier = notifier;
        this.mail = mail;
    }

    public Sent send(User u) {
        if (u.isEmailVerified()) throw new BadRequestException(ErrorCode.ALREADY_VERIFIED);
        Instant now = Instant.now();
        if (u.getVerifyCodeSentAt() != null && u.getVerifyCodeSentAt().isAfter(now.minus(RESEND_AFTER))) {
            throw new TooManyRequestsException(ErrorCode.TOO_SOON);
        }
        String code = String.format("%06d", random.nextInt(1_000_000));
        u.setVerifyCodeHash(encoder.encode(code));
        u.setVerifyCodeSentAt(now);
        u.setVerifyCodeExpiresAt(now.plus(TTL));
        u.setVerifyAttempts(0);
        users.save(u);
        notifier.verificationCode(u, code);
        if (!mail.enabled()) log.info("Verification code for {}: {} (email sending is not configured)", u.getEmail(), code);
        return new Sent(now, u.getVerifyCodeExpiresAt(), mail.enabled());
    }

    public User confirm(User u, String code) {
        if (u.isEmailVerified()) return u;
        if (u.getVerifyCodeHash() == null || u.getVerifyCodeExpiresAt() == null || u.getVerifyCodeExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException(ErrorCode.CODE_EXPIRED);
        }
        if (u.getVerifyAttempts() >= MAX_ATTEMPTS) {
            throw new TooManyRequestsException(ErrorCode.TOO_MANY_ATTEMPTS);
        }
        if (code == null || !encoder.matches(code.trim(), u.getVerifyCodeHash())) {
            u.setVerifyAttempts(u.getVerifyAttempts() + 1);
            users.save(u);
            throw new BadRequestException(ErrorCode.WRONG_CODE);
        }
        u.setEmailVerified(true);
        u.setVerifyCodeHash(null);
        u.setVerifyCodeExpiresAt(null);
        u.setVerifyAttempts(0);
        return users.save(u);
    }
}
