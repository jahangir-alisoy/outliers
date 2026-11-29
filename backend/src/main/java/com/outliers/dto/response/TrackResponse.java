package com.outliers.dto.response;

import lombok.Builder;

import java.util.List;

@Builder
public record TrackResponse(UserSummaryResponse mentee, TrackStatsResponse stats, List<GoalResponse> goals,
                            List<AchievementResponse> achievements, List<ActivityResponse> activity,
                            List<WeekResponse> weeks, List<TaskResponse> upcoming) {
}
