package com.outliers.dto.response;

import lombok.Builder;

@Builder
public record TrackStatsResponse(int tasksTotal, int tasksDone, int tasksInProgress, int tasksTodo,
                                 int tasksSubmitted, int tasksOverdue, int goalsActive, int goalsAchieved,
                                 int achievements, int completion) {
}
