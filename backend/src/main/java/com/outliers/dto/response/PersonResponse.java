package com.outliers.dto.response;

import com.outliers.model.User;
import com.outliers.util.enums.ConnectionState;
import com.outliers.util.enums.Role;
import lombok.Builder;

@Builder
public record PersonResponse(Long id, String firstName, String lastName, Role role, String headline, String avatarUrl,
                             String location, ConnectionState connection, Long connectionId, boolean verified) {
    public static PersonResponse from(User user, ConnectionState connection, Long connectionId) {
        return PersonResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .headline(user.getHeadline())
                .avatarUrl(user.getAvatarUrl())
                .location(user.getLocation())
                .connection(connection)
                .connectionId(connectionId)
                .verified(user.isEmailVerified())
                .build();
    }
}
