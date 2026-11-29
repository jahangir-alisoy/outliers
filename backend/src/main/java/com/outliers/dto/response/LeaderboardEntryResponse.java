package com.outliers.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Builder(toBuilder = true)
public record LeaderboardEntryResponse(int rank, UserSummaryResponse user, int xp, int streak, int bestStreak,
                                       int done, int total, boolean completed, boolean activeToday,
                                       boolean postedToday, LocalDate lastActiveOn, Map<Long, Integer> completions,
                                       List<Long> doneToday) {
}
