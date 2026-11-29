package com.outliers.dto.response;

import com.outliers.util.enums.EventStatus;
import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

@Builder
public record EventResponse(Long id, String title, String description, String icon, LocalDate startDate,
                            LocalDate endDate, EventStatus status, UserSummaryResponse owner, boolean dailyReminder,
                            boolean awardAchievement, boolean canManage, boolean participant, LocalDate today,
                            int updateXp, int progress, List<StepResponse> steps,
                            List<LeaderboardEntryResponse> leaderboard, LeaderboardEntryResponse me) {
}
