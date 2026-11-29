package com.outliers.dto.response;

import com.outliers.model.MenteeGroup;
import com.outliers.model.User;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

public record GroupResponse(Long id, String name, UserSummaryResponse owner, List<UserSummaryResponse> members,
                            Instant createdAt) {
    public static GroupResponse from(MenteeGroup group) {
        List<UserSummaryResponse> members = group.getMembers().stream()
                .sorted(Comparator.comparing(User::fullName, String.CASE_INSENSITIVE_ORDER))
                .map(UserSummaryResponse::from)
                .toList();
        return new GroupResponse(group.getId(), group.getName(), UserSummaryResponse.from(group.getOwner()), members,
                group.getCreatedAt());
    }
}
