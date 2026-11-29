package com.outliers.service;

import com.outliers.dto.request.DeleteAccountRequest;
import com.outliers.dto.request.PasswordChangeRequest;
import com.outliers.dto.request.ProfileUpdateRequest;
import com.outliers.dto.request.VerificationCodeRequest;
import com.outliers.dto.response.MeResponse;
import com.outliers.dto.response.SummaryResponse;
import com.outliers.dto.response.VerificationResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.model.User;
import com.outliers.repository.ConnectionRepository;
import com.outliers.repository.MessageRepository;
import com.outliers.repository.TaskRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.util.TextUtils;
import com.outliers.util.enums.ConnectionStatus;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.Language;
import com.outliers.util.enums.Role;
import com.outliers.util.enums.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class MeService {
    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final ConnectionRepository connectionRepository;
    private final TaskRepository taskRepository;
    private final StorageService storageService;
    private final PasswordEncoder passwordEncoder;
    private final VerificationService verificationService;
    private final AccountService accountService;

    public MeResponse get() {
        return MeResponse.from(currentUser.get());
    }

    @Transactional
    public MeResponse update(ProfileUpdateRequest request) {
        User user = currentUser.get();
        if (StringUtils.hasText(request.firstName())) {
            user.setFirstName(request.firstName().strip());
        }
        if (StringUtils.hasText(request.lastName())) {
            user.setLastName(request.lastName().strip());
        }
        updateIfPresent(request.headline(), user::setHeadline);
        updateIfPresent(request.bio(), user::setBio);
        updateIfPresent(request.location(), user::setLocation);
        updateIfPresent(request.linkedin(), user::setLinkedin);
        updateIfPresent(request.github(), user::setGithub);
        updateIfPresent(request.instagram(), user::setInstagram);
        updateIfPresent(request.website(), user::setWebsite);
        Language.find(request.language()).ifPresent(language -> user.setLanguage(language.code()));
        if (request.emailReminders() != null) {
            user.setEmailReminders(request.emailReminders());
        }
        return MeResponse.from(userRepository.save(user));
    }

    @Transactional
    public MeResponse updateAvatar(MultipartFile file) {
        return updatePhoto(User::setAvatarUrl, storageService.saveImage(file));
    }

    @Transactional
    public MeResponse removeAvatar() {
        return updatePhoto(User::setAvatarUrl, null);
    }

    @Transactional
    public MeResponse updateCover(MultipartFile file) {
        return updatePhoto(User::setCoverUrl, storageService.saveImage(file));
    }

    @Transactional
    public MeResponse removeCover() {
        return updatePhoto(User::setCoverUrl, null);
    }

    @Transactional
    public void changePassword(PasswordChangeRequest request) {
        User user = currentUser.get();
        requirePassword(user, request.currentPassword());
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    public void deleteAccount(DeleteAccountRequest request) {
        User user = currentUser.get();
        requirePassword(user, request.password());
        accountService.delete(user.getId());
    }

    public VerificationResponse sendVerificationCode() {
        return verificationService.send(currentUser.get());
    }

    public MeResponse confirmVerification(VerificationCodeRequest request) {
        return MeResponse.from(verificationService.confirm(currentUser.get(), request.code()));
    }

    public SummaryResponse summary() {
        User user = currentUser.get();
        long openTasks = user.getRole() == Role.MENTEE
                ? taskRepository.countByMentee_IdAndStatusIn(user.getId(), TaskStatus.open())
                : taskRepository.countByMentor_IdAndStatus(user.getId(), TaskStatus.SUBMITTED);
        return new SummaryResponse(messageRepository.countByRecipient_IdAndReadAtIsNull(user.getId()),
                connectionRepository.countIncoming(user.getId(), ConnectionStatus.PENDING), openTasks);
    }

    private MeResponse updatePhoto(BiConsumer<User, String> setter, String url) {
        User user = currentUser.get();
        setter.accept(user, url);
        return MeResponse.from(userRepository.save(user));
    }

    private void requirePassword(User user, String password) {
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BadRequestException(ErrorCode.WRONG_PASSWORD);
        }
    }

    private static void updateIfPresent(String value, Consumer<String> setter) {
        if (value != null) {
            setter.accept(TextUtils.clean(value));
        }
    }
}
