package com.outliers.service;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.TooManyRequestsException;
import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import com.outliers.security.DataEncryptor;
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
public class PasswordResetService {
    private static final Duration TTL = Duration.ofMinutes(15);
    private static final Duration RESEND_AFTER = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final DataEncryptor encryptor;
    private final PasswordEncoder passwordEncoder;
    private final Notifier notifier;
    private final EmailService emailService;
    private final OneTimeCodeGenerator codeGenerator;

    public void send(String email) {
        User user = userRepository.findByEmailHash(encryptor.emailIndex(email)).orElse(null);
        Instant now = Instant.now();
        if (user == null || (user.getResetCodeSentAt() != null && user.getResetCodeSentAt().isAfter(now.minus(RESEND_AFTER)))) {
            return;
        }
        String code = codeGenerator.next();
        user.setResetCodeHash(passwordEncoder.encode(code));
        user.setResetCodeSentAt(now);
        user.setResetCodeExpiresAt(now.plus(TTL));
        user.setResetAttempts(0);
        userRepository.save(user);
        notifier.passwordReset(user, code);
        if (!emailService.enabled()) {
            log.info("Password reset code for {}: {} (email sending is not configured)", TextUtils.maskEmail(user.getEmail()), code);
        }
    }

    public User reset(String email, String code, String password) {
        User user = userRepository.findByEmailHash(encryptor.emailIndex(email))
                .orElseThrow(() -> new BadRequestException(ErrorCode.WRONG_CODE));
        if (user.getResetCodeHash() == null || user.getResetCodeExpiresAt() == null
                || user.getResetCodeExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException(ErrorCode.CODE_EXPIRED);
        }
        if (user.getResetAttempts() >= MAX_ATTEMPTS) {
            throw new TooManyRequestsException(ErrorCode.TOO_MANY_ATTEMPTS);
        }
        if (code == null || !passwordEncoder.matches(code.strip(), user.getResetCodeHash())) {
            user.setResetAttempts(user.getResetAttempts() + 1);
            userRepository.save(user);
            throw new BadRequestException(ErrorCode.WRONG_CODE);
        }
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setEmailVerified(true);
        user.setResetCodeHash(null);
        user.setResetCodeExpiresAt(null);
        user.setResetAttempts(0);
        return userRepository.save(user);
    }
}
