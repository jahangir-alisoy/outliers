package com.outliers.dto.response;

public record SummaryResponse(long unreadMessages, long pendingRequests, long openTasks) {
}
