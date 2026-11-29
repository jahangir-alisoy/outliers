package com.outliers.dto.response;

import com.outliers.model.Message;

import java.time.Instant;

public record MessageResponse(Long id, Long senderId, Long recipientId, String content, Instant createdAt,
                              Instant readAt) {
    public static MessageResponse from(Message message) {
        return new MessageResponse(message.getId(), message.getSender().getId(), message.getRecipient().getId(),
                message.getContent(), message.getCreatedAt(), message.getReadAt());
    }
}
