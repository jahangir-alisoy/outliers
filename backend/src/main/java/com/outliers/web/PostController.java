package com.outliers.web;

import com.outliers.model.Comment;
import com.outliers.model.Post;
import com.outliers.model.User;
import com.outliers.repo.CommentRepository;
import com.outliers.repo.PostRepository;
import com.outliers.repo.UserRepository;
import com.outliers.security.CurrentUser;
import com.outliers.service.Access;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/posts")
public class PostController {
    public record CreateRequest(@Size(max = 5000) String content, @NotNull Post.Visibility visibility,
                                List<Long> viewerIds, String imageUrl) {}

    public record CommentRequest(@NotBlank @Size(max = 2000) String content) {}

    private static final int PAGE = 20;

    private final CurrentUser current;
    private final UserRepository users;
    private final PostRepository posts;
    private final CommentRepository comments;
    private final Access access;

    public PostController(CurrentUser current, UserRepository users, PostRepository posts, CommentRepository comments,
                          Access access) {
        this.current = current;
        this.users = users;
        this.posts = posts;
        this.comments = comments;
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
        String content = r.content() == null ? "" : r.content().trim();
        String image = r.imageUrl() != null && r.imageUrl().startsWith("/uploads/") ? r.imageUrl() : null;
        if (content.isEmpty() && image == null) throw Access.bad("empty_post");

        Post post = new Post();
        post.setAuthor(me);
        post.setContent(content);
        post.setImageUrl(image);
        post.setVisibility(r.visibility());
        if (r.visibility() == Post.Visibility.CUSTOM) {
            if (r.viewerIds() == null || r.viewerIds().isEmpty()) throw Access.bad("no_viewers");
            post.setViewers(new HashSet<>(users.findAllById(r.viewerIds())));
        }
        posts.save(post);
        return dto(post, me.getId(), 0);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable Long id) {
        Post post = find(id);
        if (!post.getAuthor().getId().equals(current.id())) throw Access.forbidden();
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
        return Dtos.comment(comments.save(c));
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    public void deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        Long me = current.id();
        Comment c = comments.findById(commentId).orElseThrow(Access::notFound);
        if (!c.getPost().getId().equals(id)) throw Access.notFound();
        if (!c.getAuthor().getId().equals(me) && !c.getPost().getAuthor().getId().equals(me)) throw Access.forbidden();
        comments.delete(c);
    }

    private Post find(Long id) {
        return posts.findById(id).orElseThrow(Access::notFound);
    }

    private Post visible(Long id, Long me) {
        Post p = find(id);
        if (!access.canView(p, me)) throw Access.notFound();
        return p;
    }

    private static Dtos.PostDto dto(Post p, Long me, long commentCount) {
        boolean mine = p.getAuthor().getId().equals(me);
        return new Dtos.PostDto(p.getId(), Dtos.lite(p.getAuthor()), p.getContent(), p.getImageUrl(),
                p.getVisibility().name(),
                mine ? p.getViewers().stream().map(Dtos::lite).toList() : List.of(),
                p.getLikes().size(), p.getLikes().stream().anyMatch(u -> u.getId().equals(me)),
                commentCount, p.getCreatedAt(), mine);
    }
}
