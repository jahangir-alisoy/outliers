package com.outliers.dto.response;

import com.outliers.model.User;
import com.outliers.util.enums.Role;
import lombok.Builder;

import java.time.Instant;

@Builder
public record MeResponse(Long id, String email, String firstName, String lastName, Role role, String headline,
                         String bio, String location, String avatarUrl, String coverUrl, SocialLinksResponse socials,
                         String language, boolean emailReminders, boolean verified, Instant createdAt) {
    public static MeResponse from(User user) {
        return MeResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .headline(user.getHeadline())
                .bio(user.getBio())
                .location(user.getLocation())
                .avatarUrl(user.getAvatarUrl())
                .coverUrl(user.getCoverUrl())
                .socials(SocialLinksResponse.from(user))
                .language(user.getLanguage())
                .emailReminders(user.isEmailReminders())
                .verified(user.isEmailVerified())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
