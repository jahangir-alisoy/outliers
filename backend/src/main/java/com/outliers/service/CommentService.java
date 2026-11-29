package com.outliers.service;

import com.outliers.dto.request.CommentRequest;
import com.outliers.dto.request.CommentUpdateRequest;
import com.outliers.dto.response.CommentResponse;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Comment;
import com.outliers.model.Post;
import com.outliers.model.User;
import com.outliers.repository.CommentRepository;
import com.outliers.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentService {
    private final CurrentUser currentUser;
    private final CommentRepository commentRepository;
    private final PostService postService;

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long postId) {
        postService.findVisible(postId, currentUser.id());
        return commentRepository.findByPost_IdOrderByCreatedAtAsc(postId).stream().map(CommentResponse::from).toList();
    }

    @Transactional
    public CommentResponse add(Long postId, CommentRequest request) {
        User author = currentUser.get();
        Post post = postService.findVisible(postId, author.getId());
        Comment parent = request.parentId() == null ? null : find(postId, request.parentId()).thread();
        Comment comment = commentRepository.save(Comment.builder()
                .post(post)
                .author(author)
                .parent(parent)
                .content(request.content().strip())
                .build());
        return CommentResponse.from(comment);
    }

    @Transactional
    public CommentResponse update(Long postId, Long commentId, CommentUpdateRequest request) {
        Long authorId = currentUser.id();
        postService.findVisible(postId, authorId);
        Comment comment = find(postId, commentId);
        if (!comment.getAuthor().getId().equals(authorId)) {
            throw new ForbiddenException();
        }
        comment.setContent(request.content().strip());
        comment.setEditedAt(Instant.now());
        return CommentResponse.from(commentRepository.save(comment));
    }

    @Transactional
    public void delete(Long postId, Long commentId) {
        Long userId = currentUser.id();
        Comment comment = find(postId, commentId);
        if (!comment.getAuthor().getId().equals(userId) && !comment.getPost().isAuthor(userId)) {
            throw new ForbiddenException();
        }
        commentRepository.deleteReplies(comment.getId());
        commentRepository.delete(comment);
    }

    private Comment find(Long postId, Long commentId) {
        Comment comment = commentRepository.findById(commentId).orElseThrow(NotFoundException::new);
        if (!comment.getPost().getId().equals(postId)) {
            throw new NotFoundException();
        }
        return comment;
    }
}
