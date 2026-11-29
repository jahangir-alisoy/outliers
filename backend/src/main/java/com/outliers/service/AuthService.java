package com.outliers.service;

import com.outliers.dto.request.ForgotPasswordRequest;
import com.outliers.dto.request.LoginRequest;
import com.outliers.dto.request.RegisterRequest;
import com.outliers.dto.request.ResetPasswordRequest;
import com.outliers.dto.response.AuthResponse;
import com.outliers.dto.response.ForgotPasswordResponse;
import com.outliers.dto.response.MeResponse;
import com.outliers.handler.exception.ConflictException;
import com.outliers.handler.exception.UnauthorizedException;
import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import com.outliers.security.DataEncryptor;
import com.outliers.security.JwtService;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Language;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Notifier notifier;
    private final PasswordResetService passwordResetService;
    private final EmailService emailService;
    private final DataEncryptor encryptor;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        String emailHash = encryptor.emailIndex(email);
        if (userRepository.existsByEmailHash(emailHash)) {
            throw new ConflictException(ErrorCode.EMAIL_TAKEN);
        }
        User user = userRepository.save(User.builder()
                .email(email)
                .emailHash(emailHash)
                .passwordHash(passwordEncoder.encode(request.password()))
                .firstName(request.firstName().strip())
                .lastName(request.lastName().strip())
                .role(request.role())
                .language(Language.of(request.language()).code())
                .build());
        notifier.welcome(user);
        return authenticated(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailHash(encryptor.emailIndex(request.email()))
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS));
        return authenticated(user);
    }

    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        passwordResetService.send(request.email());
        return new ForgotPasswordResponse(true, emailService.enabled());
    }

    public AuthResponse resetPassword(ResetPasswordRequest request) {
        return authenticated(passwordResetService.reset(request.email(), request.code(), request.password()));
    }

    private AuthResponse authenticated(User user) {
        return new AuthResponse(jwtService.issue(user), MeResponse.from(user));
    }
}
