package com.outliers.dto.response;

import com.outliers.model.Comment;

import java.time.Instant;

public record CommentResponse(Long id, Long parentId, UserSummaryResponse author, String content, Instant createdAt,
                              Instant editedAt) {
    public static CommentResponse from(Comment comment) {
        Long parentId = comment.getParent() == null ? null : comment.getParent().getId();
        return new CommentResponse(comment.getId(), parentId, UserSummaryResponse.from(comment.getAuthor()),
                comment.getContent(), comment.getCreatedAt(), comment.getEditedAt());
    }
}
