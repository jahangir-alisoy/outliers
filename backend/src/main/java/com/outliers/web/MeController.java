package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.model.User;
import com.outliers.repository.ConnectionRepository;
import com.outliers.repository.MessageRepository;
import com.outliers.repository.TaskRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.service.AccountService;
import com.outliers.service.Notifier;
import com.outliers.service.StorageService;
import com.outliers.service.VerificationService;
import com.outliers.util.enums.ConnectionStatus;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Role;
import com.outliers.util.enums.TaskStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/me")
public class MeController {
    public record UpdateRequest(@Size(max = 60) String firstName, @Size(max = 60) String lastName,
                                @Size(max = 120) String headline, @Size(max = 2000) String bio,
                                @Size(max = 80) String location, @Size(max = 200) String linkedin,
                                @Size(max = 200) String github, @Size(max = 200) String instagram,
                                @Size(max = 200) String website, String language, Boolean emailReminders) {}

    public record PasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 6, max = 100) String newPassword) {}

    public record CodeRequest(@NotBlank @Size(max = 12) String code) {}

    public record DeleteRequest(@NotBlank String password) {}

    private final CurrentUser current;
    private final UserRepository users;
    private final StorageService storage;
    private final PasswordEncoder encoder;
    private final MessageRepository messages;
    private final ConnectionRepository connections;
    private final TaskRepository tasks;
    private final VerificationService verification;
    private final AccountService accounts;

    public MeController(CurrentUser current, UserRepository users, StorageService storage, PasswordEncoder encoder,
                        MessageRepository messages, ConnectionRepository connections, TaskRepository tasks,
                        VerificationService verification, AccountService accounts) {
        this.current = current;
        this.users = users;
        this.storage = storage;
        this.encoder = encoder;
        this.messages = messages;
        this.connections = connections;
        this.tasks = tasks;
        this.verification = verification;
        this.accounts = accounts;
    }

    @GetMapping
    public Dtos.Me get() {
        return Dtos.me(current.get());
    }

    @PutMapping
    public Dtos.Me update(@Valid @RequestBody UpdateRequest r) {
        User u = current.get();
        if (r.firstName() != null && !r.firstName().isBlank()) u.setFirstName(r.firstName().trim());
        if (r.lastName() != null && !r.lastName().isBlank()) u.setLastName(r.lastName().trim());
        if (r.headline() != null) u.setHeadline(Access.clean(r.headline()));
        if (r.bio() != null) u.setBio(Access.clean(r.bio()));
        if (r.location() != null) u.setLocation(Access.clean(r.location()));
        if (r.linkedin() != null) u.setLinkedin(Access.clean(r.linkedin()));
        if (r.github() != null) u.setGithub(Access.clean(r.github()));
        if (r.instagram() != null) u.setInstagram(Access.clean(r.instagram()));
        if (r.website() != null) u.setWebsite(Access.clean(r.website()));
        if (r.language() != null && Notifier.LANGS.contains(r.language())) u.setLanguage(r.language());
        if (r.emailReminders() != null) u.setEmailReminders(r.emailReminders());
        return Dtos.me(users.save(u));
    }

    @PostMapping("/avatar")
    public Dtos.Me avatar(@RequestParam("file") MultipartFile file) {
        User u = current.get();
        u.setAvatarUrl(storage.saveImage(file));
        return Dtos.me(users.save(u));
    }

    @DeleteMapping("/avatar")
    public Dtos.Me removeAvatar() {
        User u = current.get();
        u.setAvatarUrl(null);
        return Dtos.me(users.save(u));
    }

    @PostMapping("/cover")
    public Dtos.Me cover(@RequestParam("file") MultipartFile file) {
        User u = current.get();
        u.setCoverUrl(storage.saveImage(file));
        return Dtos.me(users.save(u));
    }

    @DeleteMapping("/cover")
    public Dtos.Me removeCover() {
        User u = current.get();
        u.setCoverUrl(null);
        return Dtos.me(users.save(u));
    }

    @PutMapping("/password")
    public Map<String, Boolean> password(@Valid @RequestBody PasswordRequest r) {
        User u = current.get();
        if (!encoder.matches(r.currentPassword(), u.getPasswordHash())) throw new BadRequestException(ErrorCode.WRONG_PASSWORD);
        u.setPasswordHash(encoder.encode(r.newPassword()));
        users.save(u);
        return Map.of("ok", true);
    }

    @PostMapping("/delete")
    public Map<String, Boolean> deleteAccount(@Valid @RequestBody DeleteRequest r) {
        User u = current.get();
        if (!encoder.matches(r.password(), u.getPasswordHash())) throw new BadRequestException(ErrorCode.WRONG_PASSWORD);
        accounts.delete(u.getId());
        return Map.of("deleted", true);
    }

    @PostMapping("/verification")
    public VerificationService.Sent sendVerificationCode() {
        return verification.send(current.get());
    }

    @PostMapping("/verification/confirm")
    public Dtos.Me confirmVerification(@Valid @RequestBody CodeRequest r) {
        return Dtos.me(verification.confirm(current.get(), r.code()));
    }

    @GetMapping("/summary")
    public Map<String, Long> summary() {
        User u = current.get();
        long openTasks = u.getRole() == Role.MENTEE
                ? tasks.countByMentee_IdAndStatusIn(u.getId(), List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))
                : tasks.countByMentor_IdAndStatus(u.getId(), TaskStatus.SUBMITTED);
        return Map.of(
                "unreadMessages", messages.countByRecipient_IdAndReadAtIsNull(u.getId()),
                "pendingRequests", connections.countIncoming(u.getId(), ConnectionStatus.PENDING),
                "openTasks", openTasks);
    }
}
