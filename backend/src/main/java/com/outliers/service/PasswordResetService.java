package com.outliers.service;

import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Service
public class PasswordResetService {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration TTL = Duration.ofMinutes(15);
    private static final Duration RESEND_AFTER = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    private final SecureRandom random = new SecureRandom();
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Notifier notifier;
    private final EmailService mail;

    public PasswordResetService(UserRepository users, PasswordEncoder encoder, Notifier notifier, EmailService mail) {
        this.users = users;
        this.encoder = encoder;
        this.notifier = notifier;
        this.mail = mail;
    }

    public boolean emailEnabled() {
        return mail.enabled();
    }

    public void send(String email) {
        User u = users.findByEmailIgnoreCase(email.trim()).orElse(null);
        if (u == null) return;
        Instant now = Instant.now();
        if (u.getResetCodeSentAt() != null && u.getResetCodeSentAt().isAfter(now.minus(RESEND_AFTER))) return;
        String code = String.format("%06d", random.nextInt(1_000_000));
        u.setResetCodeHash(encoder.encode(code));
        u.setResetCodeSentAt(now);
        u.setResetCodeExpiresAt(now.plus(TTL));
        u.setResetAttempts(0);
        users.save(u);
        notifier.passwordReset(u, code);
        if (!mail.enabled()) log.info("Password reset code for {}: {} (email sending is not configured)", u.getEmail(), code);
    }

    public User reset(String email, String code, String password) {
        User u = users.findByEmailIgnoreCase(email.trim()).orElseThrow(() -> Access.bad("wrong_code"));
        if (u.getResetCodeHash() == null || u.getResetCodeExpiresAt() == null || u.getResetCodeExpiresAt().isBefore(Instant.now())) {
            throw Access.bad("code_expired");
        }
        if (u.getResetAttempts() >= MAX_ATTEMPTS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "too_many_attempts");
        }
        if (code == null || !encoder.matches(code.trim(), u.getResetCodeHash())) {
            u.setResetAttempts(u.getResetAttempts() + 1);
            users.save(u);
            throw Access.bad("wrong_code");
        }
        u.setPasswordHash(encoder.encode(password));
        u.setEmailVerified(true);
        u.setResetCodeHash(null);
        u.setResetCodeExpiresAt(null);
        u.setResetAttempts(0);
        return users.save(u);
    }
}
