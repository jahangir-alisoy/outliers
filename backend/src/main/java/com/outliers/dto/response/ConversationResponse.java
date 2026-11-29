package com.outliers.dto.response;

public record ConversationResponse(UserSummaryResponse user, MessageResponse last, long unread) {
}
