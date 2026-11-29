package com.outliers.dto.response;

import com.outliers.util.enums.EventStatus;
import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

@Builder
public record EventSummaryResponse(Long id, String title, String icon, LocalDate startDate, LocalDate endDate,
                                   EventStatus status, UserSummaryResponse owner,
                                   List<UserSummaryResponse> participants, int participantCount, int stepCount,
                                   int activeToday, int progress, boolean canManage, boolean participant,
                                   boolean canJoin, LeaderboardEntryResponse me) {
}
