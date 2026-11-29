package com.outliers.web;

import com.outliers.handler.exception.BadRequestException;
import com.outliers.handler.exception.ForbiddenException;
import com.outliers.handler.exception.NotFoundException;
import com.outliers.model.Attachment;
import com.outliers.model.Comment;
import com.outliers.model.MenteeGroup;
import com.outliers.model.Post;
import com.outliers.model.User;
import com.outliers.repository.CommentRepository;
import com.outliers.repository.MenteeGroupRepository;
import com.outliers.repository.PostRepository;
import com.outliers.repository.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import com.outliers.util.enums.ErrorCode;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.PostVisibility;
import com.outliers.web.Inputs.FileRef;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/posts")
public class PostController {
    public record CreateRequest(@Size(max = 5000) String content, @NotNull PostVisibility visibility,
                                List<Long> viewerIds, Long groupId,
                                @Size(max = 10) List<@Valid FileRef> files,
                                @Size(max = 5) List<@NotBlank @Size(max = 1000) String> links) {}

    public record CommentRequest(@NotBlank @Size(max = 2000) String content, Long parentId) {}

    public record CommentEdit(@NotBlank @Size(max = 2000) String content) {}

    private static final int PAGE = 20;

    private final CurrentUser current;
    private final UserRepository users;
    private final PostRepository posts;
    private final CommentRepository comments;
    private final MenteeGroupRepository groups;
    private final Access access;

    public PostController(CurrentUser current, UserRepository users, PostRepository posts, CommentRepository comments,
                          MenteeGroupRepository groups, Access access) {
        this.current = current;
        this.users = users;
        this.posts = posts;
        this.comments = comments;
        this.groups = groups;
        this.access = access;
    }

    @GetMapping
    public List<Dtos.PostDto> feed(@RequestParam(defaultValue = "0") int page, @RequestParam(required = false) Long authorId) {
        Long me = current.id();
        Pageable p = PageRequest.of(Math.max(page, 0), PAGE);
        List<Post> list = authorId == null ? posts.feed(me, p) : posts.byAuthor(me, authorId, p);
        Map<Long, Long> counts = new HashMap<>();
        if (!list.isEmpty()) {
            for (Object[] row : comments.countByPostIds(list.stream().map(Post::getId).toList())) {
                counts.put((Long) row[0], (Long) row[1]);
            }
        }
        return list.stream().map(x -> dto(x, me, counts.getOrDefault(x.getId(), 0L))).toList();
    }

    @PostMapping
    @Transactional
    public Dtos.PostDto create(@Valid @RequestBody CreateRequest r) {
        User me = current.get();
        Post post = new Post();
        post.setAuthor(me);
        apply(post, r, me);
        posts.save(post);
        return dto(post, me.getId(), 0);
    }

    @PutMapping("/{id}")
    @Transactional
    public Dtos.PostDto update(@PathVariable Long id, @Valid @RequestBody CreateRequest r) {
        User me = current.get();
        Post post = find(id);
        if (!post.getAuthor().getId().equals(me.getId())) throw new ForbiddenException();
        apply(post, r, me);
        post.setEditedAt(Instant.now());
        posts.save(post);
        return dto(post, me.getId(), comments.countByPost_Id(id));
    }

    private void apply(Post post, CreateRequest r, User me) {
        String content = r.content() == null ? "" : r.content().trim();
        List<Attachment> files = Inputs.files(r.files());
        List<String> links = Inputs.links(r.links());
        if (content.isEmpty() && files.isEmpty() && links.isEmpty() && post.getKind() == PostKind.POST) {
            throw new BadRequestException(ErrorCode.EMPTY_POST);
        }

        post.setContent(content);
        post.getFiles().clear();
        post.getFiles().addAll(files);
        post.getLinks().clear();
        post.getLinks().addAll(links);
        post.setVisibility(r.visibility());
        post.getViewers().clear();
        post.setGroup(null);
        if (r.visibility() == PostVisibility.CUSTOM) {
            if (r.viewerIds() == null || r.viewerIds().isEmpty()) throw new BadRequestException(ErrorCode.NO_VIEWERS);
            post.getViewers().addAll(users.findAllById(r.viewerIds()));
        }
        if (r.visibility() == PostVisibility.GROUP) {
            MenteeGroup g = r.groupId() == null ? null : groups.findById(r.groupId()).orElse(null);
            if (g == null) throw new BadRequestException(ErrorCode.NO_GROUP);
            if (!Access.inGroup(g, me.getId())) throw new ForbiddenException();
            post.setGroup(g);
        }
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable Long id) {
        Post post = find(id);
        if (!post.getAuthor().getId().equals(current.id())) throw new ForbiddenException();
        comments.deleteRepliesOfPost(id);
        comments.deleteByPost(id);
        posts.delete(post);
    }

    @PostMapping("/{id}/like")
    @Transactional
    public Dtos.PostDto like(@PathVariable Long id) {
        Long me = current.id();
        Post post = visible(id, me);
        if (!post.getLikes().removeIf(u -> u.getId().equals(me))) post.getLikes().add(users.getReferenceById(me));
        posts.save(post);
        return dto(post, me, comments.countByPost_Id(id));
    }

    @GetMapping("/{id}/comments")
    public List<Dtos.CommentDto> listComments(@PathVariable Long id) {
        visible(id, current.id());
        return comments.findByPost_IdOrderByCreatedAtAsc(id).stream().map(Dtos::comment).toList();
    }

    @PostMapping("/{id}/comments")
    public Dtos.CommentDto addComment(@PathVariable Long id, @Valid @RequestBody CommentRequest r) {
        User me = current.get();
        Post post = visible(id, me.getId());
        Comment c = new Comment();
        c.setPost(post);
        c.setAuthor(me);
        c.setContent(r.content().trim());
        if (r.parentId() != null) {
            Comment parent = comment(id, r.parentId());
            c.setParent(parent.getParent() != null ? parent.getParent() : parent);
        }
        return Dtos.comment(comments.save(c));
    }

    @PutMapping("/{id}/comments/{commentId}")
    @Transactional
    public Dtos.CommentDto editComment(@PathVariable Long id, @PathVariable Long commentId,
                                       @Valid @RequestBody CommentEdit r) {
        Long me = current.id();
        visible(id, me);
        Comment c = comment(id, commentId);
        if (!c.getAuthor().getId().equals(me)) throw new ForbiddenException();
        c.setContent(r.content().trim());
        c.setEditedAt(Instant.now());
        return Dtos.comment(comments.save(c));
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    @Transactional
    public void deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        Long me = current.id();
        Comment c = comment(id, commentId);
        if (!c.getAuthor().getId().equals(me) && !c.getPost().getAuthor().getId().equals(me)) throw new ForbiddenException();
        comments.deleteReplies(c.getId());
        comments.delete(c);
    }

    private Comment comment(Long postId, Long commentId) {
        Comment c = comments.findById(commentId).orElseThrow(NotFoundException::new);
        if (!c.getPost().getId().equals(postId)) throw new NotFoundException();
        return c;
    }

    private Post find(Long id) {
        return posts.findById(id).orElseThrow(NotFoundException::new);
    }

    private Post visible(Long id, Long me) {
        Post p = find(id);
        if (!access.canView(p, me)) throw new NotFoundException();
        return p;
    }

    private static Dtos.PostDto dto(Post p, Long me, long commentCount) {
        boolean mine = p.getAuthor().getId().equals(me);
        Dtos.GroupRef group = p.getGroup() == null ? null : new Dtos.GroupRef(p.getGroup().getId(), p.getGroup().getName());
        return new Dtos.PostDto(p.getId(), Dtos.lite(p.getAuthor()), p.getContent(),
                p.getFiles().stream().map(Dtos::file).toList(), List.copyOf(p.getLinks()),
                p.getVisibility().name(), group,
                mine ? p.getViewers().stream().map(Dtos::lite).toList() : List.of(),
                p.getLikes().size(), p.getLikes().stream().anyMatch(u -> u.getId().equals(me)),
                commentCount, p.getCreatedAt(), p.getEditedAt(), mine, p.getKind().name(),
                p.getKind() == PostKind.POST ? null
                        : new Dtos.Highlight(p.getHighlightTitle(), p.getHighlightIcon(), Dtos.lite(p.getHighlightBy())));
    }
}
