package com.outliers.web;

import com.outliers.handler.exception.ConflictException;
import com.outliers.handler.exception.UnauthorizedException;
import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import com.outliers.security.JwtService;
import com.outliers.service.Notifier;
import com.outliers.service.PasswordResetService;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record RegisterRequest(@NotBlank @Email @Size(max = 160) String email,
                                  @NotBlank @Size(min = 6, max = 100) String password,
                                  @NotBlank @Size(max = 60) String firstName,
                                  @NotBlank @Size(max = 60) String lastName,
                                  @NotNull Role role,
                                  String language) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record AuthResponse(String token, Dtos.Me user) {}

    public record ForgotRequest(@NotBlank @Email @Size(max = 160) String email) {}

    public record ResetRequest(@NotBlank @Email @Size(max = 160) String email, @NotBlank @Size(max = 12) String code,
                               @NotBlank @Size(min = 6, max = 100) String password) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final Notifier notifier;
    private final PasswordResetService resets;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt, Notifier notifier,
                          PasswordResetService resets) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.notifier = notifier;
        this.resets = resets;
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) throw new ConflictException(ErrorCode.EMAIL_TAKEN);
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setFirstName(r.firstName().trim());
        u.setLastName(r.lastName().trim());
        u.setRole(r.role());
        if (r.language() != null && Notifier.LANGS.contains(r.language())) u.setLanguage(r.language());
        users.save(u);
        notifier.welcome(u);
        return new AuthResponse(jwt.issue(u), Dtos.me(u));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest r) {
        User u = users.findByEmailIgnoreCase(r.email().trim())
                .filter(x -> encoder.matches(r.password(), x.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.INVALID_CREDENTIALS));
        return new AuthResponse(jwt.issue(u), Dtos.me(u));
    }

    @PostMapping("/forgot")
    public Map<String, Boolean> forgot(@Valid @RequestBody ForgotRequest r) {
        resets.send(r.email());
        return Map.of("sent", true, "emailed", resets.emailEnabled());
    }

    @PostMapping("/reset")
    public AuthResponse reset(@Valid @RequestBody ResetRequest r) {
        User u = resets.reset(r.email(), r.code(), r.password());
        return new AuthResponse(jwt.issue(u), Dtos.me(u));
    }
}
