package com.outliers.controller;

import com.outliers.dto.request.CommentRequest;
import com.outliers.dto.request.CommentUpdateRequest;
import com.outliers.dto.request.PostRequest;
import com.outliers.dto.response.CommentResponse;
import com.outliers.dto.response.PostResponse;
import com.outliers.service.CommentService;
import com.outliers.service.PostService;
import com.outliers.util.constants.ApiPaths;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.POSTS)
@RequiredArgsConstructor
public class PostController {
    private final PostService postService;
    private final CommentService commentService;

    @GetMapping
    public ResponseEntity<List<PostResponse>> feed(@RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(required = false) Long authorId) {
        return ResponseEntity.ok(postService.feed(page, authorId));
    }

    @PostMapping
    public ResponseEntity<PostResponse> create(@Valid @RequestBody PostRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(postService.create(request));
    }

    @PutMapping(ApiPaths.BY_ID)
    public ResponseEntity<PostResponse> update(@PathVariable Long id, @Valid @RequestBody PostRequest request) {
        return ResponseEntity.ok(postService.update(id, request));
    }

    @DeleteMapping(ApiPaths.BY_ID)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        postService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<PostResponse> toggleLike(@PathVariable Long id) {
        return ResponseEntity.ok(postService.toggleLike(id));
    }

    @GetMapping(ApiPaths.COMMENTS)
    public ResponseEntity<List<CommentResponse>> comments(@PathVariable Long id) {
        return ResponseEntity.ok(commentService.list(id));
    }

    @PostMapping(ApiPaths.COMMENTS)
    public ResponseEntity<CommentResponse> addComment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(commentService.add(id, request));
    }

    @PutMapping(ApiPaths.COMMENT_BY_ID)
    public ResponseEntity<CommentResponse> updateComment(@PathVariable Long id, @PathVariable Long commentId,
                                                         @Valid @RequestBody CommentUpdateRequest request) {
        return ResponseEntity.ok(commentService.update(id, commentId, request));
    }

    @DeleteMapping(ApiPaths.COMMENT_BY_ID)
    public ResponseEntity<Void> deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        commentService.delete(id, commentId);
        return ResponseEntity.noContent().build();
    }
}
