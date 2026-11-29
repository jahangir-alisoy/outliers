package com.outliers.web;

import com.outliers.model.User;
import com.outliers.repo.UserRepository;
import com.outliers.security.JwtService;
import com.outliers.service.Access;
import com.outliers.service.Notifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record RegisterRequest(@NotBlank @Email @Size(max = 160) String email,
                                  @NotBlank @Size(min = 6, max = 100) String password,
                                  @NotBlank @Size(max = 60) String firstName,
                                  @NotBlank @Size(max = 60) String lastName,
                                  @NotNull User.Role role,
                                  String language) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record AuthResponse(String token, Dtos.Me user) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final Notifier notifier;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt, Notifier notifier) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.notifier = notifier;
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) throw Access.conflict("email_taken");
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
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid_credentials"));
        return new AuthResponse(jwt.issue(u), Dtos.me(u));
    }
}
