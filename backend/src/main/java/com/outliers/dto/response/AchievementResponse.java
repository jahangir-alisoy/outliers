package com.outliers.dto.response;

import com.outliers.model.Achievement;

import java.time.Instant;

public record AchievementResponse(Long id, Long menteeId, UserSummaryResponse mentor, String title,
                                  String description, String icon, Instant createdAt) {
    public static AchievementResponse from(Achievement achievement) {
        return new AchievementResponse(achievement.getId(), achievement.getMentee().getId(),
                UserSummaryResponse.from(achievement.getMentor()), achievement.getTitle(),
                achievement.getDescription(), achievement.getIcon(), achievement.getCreatedAt());
    }
}
