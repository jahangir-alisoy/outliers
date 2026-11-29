package com.outliers.dto.response;

import com.outliers.model.User;
import com.outliers.util.enums.ConnectionState;
import com.outliers.util.enums.Role;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ProfileResponse(Long id, String firstName, String lastName, Role role, String headline, String bio,
                              String location, String avatarUrl, String coverUrl, SocialLinksResponse socials,
                              Instant createdAt, ConnectionState connection, Long connectionId, boolean verified) {
    public static ProfileResponse from(User user, ConnectionState connection, Long connectionId) {
        return ProfileResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .headline(user.getHeadline())
                .bio(user.getBio())
                .location(user.getLocation())
                .avatarUrl(user.getAvatarUrl())
                .coverUrl(user.getCoverUrl())
                .socials(SocialLinksResponse.from(user))
                .createdAt(user.getCreatedAt())
                .connection(connection)
                .connectionId(connectionId)
                .verified(user.isEmailVerified())
                .build();
    }
}
