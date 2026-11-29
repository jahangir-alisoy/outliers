package com.outliers.dto.response;

import com.outliers.model.User;
import com.outliers.util.enums.Role;
import lombok.Builder;

@Builder
public record UserSummaryResponse(Long id, String firstName, String lastName, Role role, String headline,
                                  String avatarUrl, boolean verified) {
    public static UserSummaryResponse from(User user) {
        if (user == null) {
            return null;
        }
        return UserSummaryResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .headline(user.getHeadline())
                .avatarUrl(user.getAvatarUrl())
                .verified(user.isEmailVerified())
                .build();
    }
}
