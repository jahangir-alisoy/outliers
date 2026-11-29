package com.outliers.service;

import com.outliers.dto.request.PostRequest;
import com.outliers.dto.response.PostResponse;
import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Attachment;
import com.outliers.model.MenteeGroup;
import com.outliers.model.Post;
import com.outliers.model.User;
import com.outliers.repository.CommentRepository;
import com.outliers.repository.MenteeGroupRepository;
import com.outliers.repository.PostRepository;
import com.outliers.repository.UserRepository;
import com.outliers.repository.projection.IdCount;
import com.outliers.security.CurrentUser;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.PostVisibility;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostService {
    private static final int PAGE_SIZE = 20;

    private final CurrentUser currentUser;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final MenteeGroupRepository groupRepository;
    private final AccessService accessService;
    private final AttachmentService attachmentService;

    @Transactional(readOnly = true)
    public List<PostResponse> feed(int page, Long authorId) {
        Long viewerId = currentUser.id();
        List<Post> posts = postRepository.findVisible(viewerId, authorId, PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        Map<Long, Long> commentCounts = commentCounts(posts);
        return posts.stream()
                .map(post -> PostResponse.from(post, viewerId, commentCounts.getOrDefault(post.getId(), 0L)))
                .toList();
    }

    @Transactional
    public PostResponse create(PostRequest request) {
        User author = currentUser.get();
        Post post = Post.builder().author(author).build();
        apply(post, request, author);
        return PostResponse.from(postRepository.save(post), author.getId(), 0);
    }

    @Transactional
    public PostResponse update(Long id, PostRequest request) {
        User author = currentUser.get();
        Post post = ownedBy(id, author.getId());
        apply(post, request, author);
        post.setEditedAt(Instant.now());
        return PostResponse.from(postRepository.save(post), author.getId(), commentRepository.countByPost_Id(id));
    }

    @Transactional
    public void delete(Long id) {
        Post post = ownedBy(id, currentUser.id());
        commentRepository.deleteRepliesOfPost(id);
        commentRepository.deleteByPost(id);
        postRepository.delete(post);
    }

    @Transactional
    public PostResponse toggleLike(Long id) {
        Long viewerId = currentUser.id();
        Post post = findVisible(id, viewerId);
        boolean removed = post.getLikes().removeIf(user -> user.getId().equals(viewerId));
        if (!removed) {
            post.getLikes().add(userRepository.getReferenceById(viewerId));
        }
        return PostResponse.from(postRepository.save(post), viewerId, commentRepository.countByPost_Id(id));
    }

    public Post findVisible(Long id, Long viewerId) {
        Post post = postRepository.findById(id).orElseThrow(NotFoundException::new);
        if (!accessService.canView(post, viewerId)) {
            throw new NotFoundException();
        }
        return post;
    }

    private Post ownedBy(Long id, Long userId) {
        Post post = postRepository.findById(id).orElseThrow(NotFoundException::new);
        if (!post.isAuthor(userId)) {
            throw new ForbiddenException();
        }
        return post;
    }

    private void apply(Post post, PostRequest request, User author) {
        String content = request.content() == null ? "" : request.content().strip();
        List<Attachment> files = attachmentService.files(request.files());
        List<String> links = attachmentService.links(request.links());
        if (content.isEmpty() && files.isEmpty() && links.isEmpty() && post.getKind() == PostKind.POST) {
            throw new BadRequestException(ErrorCode.EMPTY_POST);
        }
        post.setContent(content);
        replace(post.getFiles(), files);
        replace(post.getLinks(), links);
        post.setVisibility(request.visibility());
        post.getViewers().clear();
        post.setGroup(null);
        if (request.visibility() == PostVisibility.CUSTOM) {
            if (request.viewerIds() == null || request.viewerIds().isEmpty()) {
                throw new BadRequestException(ErrorCode.NO_VIEWERS);
            }
            post.getViewers().addAll(userRepository.findAllById(request.viewerIds()));
        }
        if (request.visibility() == PostVisibility.GROUP) {
            post.setGroup(audience(request.groupId(), author));
        }
    }

    private MenteeGroup audience(Long groupId, User author) {
        MenteeGroup group = groupId == null ? null : groupRepository.findById(groupId).orElse(null);
        if (group == null) {
            throw new BadRequestException(ErrorCode.NO_GROUP);
        }
        if (!group.includes(author.getId())) {
            throw new ForbiddenException();
        }
        return group;
    }

    private Map<Long, Long> commentCounts(List<Post> posts) {
        if (posts.isEmpty()) {
            return Map.of();
        }
        return commentRepository.countByPostIds(posts.stream().map(Post::getId).toList()).stream()
                .collect(Collectors.toMap(IdCount::id, IdCount::count));
    }

    private static <T> void replace(Collection<T> target, Collection<T> values) {
        target.clear();
        target.addAll(values);
    }
}
