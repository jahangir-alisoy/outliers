package com.outliers.service;

import com.outliers.dto.response.VerificationResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.TooManyRequestsException;
import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationService {
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_AFTER = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Notifier notifier;
    private final EmailService emailService;
    private final OneTimeCodeGenerator codeGenerator;

    public VerificationResponse send(User user) {
        if (user.isEmailVerified()) {
            throw new BadRequestException(ErrorCode.ALREADY_VERIFIED);
        }
        Instant now = Instant.now();
        if (user.getVerifyCodeSentAt() != null && user.getVerifyCodeSentAt().isAfter(now.minus(RESEND_AFTER))) {
            throw new TooManyRequestsException(ErrorCode.TOO_SOON);
        }
        String code = codeGenerator.next();
        user.setVerifyCodeHash(passwordEncoder.encode(code));
        user.setVerifyCodeSentAt(now);
        user.setVerifyCodeExpiresAt(now.plus(TTL));
        user.setVerifyAttempts(0);
        userRepository.save(user);
        notifier.verificationCode(user, code);
        if (!emailService.enabled()) {
            log.info("Verification code for {}: {} (email sending is not configured)", TextUtils.maskEmail(user.getEmail()), code);
        }
        return new VerificationResponse(now, user.getVerifyCodeExpiresAt(), emailService.enabled());
    }

    public User confirm(User user, String code) {
        if (user.isEmailVerified()) {
            return user;
        }
        if (user.getVerifyCodeHash() == null || user.getVerifyCodeExpiresAt() == null
                || user.getVerifyCodeExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException(ErrorCode.CODE_EXPIRED);
        }
        if (user.getVerifyAttempts() >= MAX_ATTEMPTS) {
            throw new TooManyRequestsException(ErrorCode.TOO_MANY_ATTEMPTS);
        }
        if (code == null || !passwordEncoder.matches(code.strip(), user.getVerifyCodeHash())) {
            user.setVerifyAttempts(user.getVerifyAttempts() + 1);
            userRepository.save(user);
            throw new BadRequestException(ErrorCode.WRONG_CODE);
        }
        user.setEmailVerified(true);
        user.setVerifyCodeHash(null);
        user.setVerifyCodeExpiresAt(null);
        user.setVerifyAttempts(0);
        return userRepository.save(user);
    }
}
