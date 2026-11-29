package com.outliers.service;

import com.outliers.model.Achievement;
import com.outliers.model.Goal;
import com.outliers.model.Post;
import com.outliers.repo.CommentRepository;
import com.outliers.repo.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MilestoneService {
    private final PostRepository posts;
    private final CommentRepository comments;

    public MilestoneService(PostRepository posts, CommentRepository comments) {
        this.posts = posts;
        this.comments = comments;
    }

    @Transactional
    public void goalAchieved(Goal g) {
        if (!posts.findByKindAndSourceId(Post.Kind.GOAL, g.getId()).isEmpty()) return;
        Post p = milestone(Post.Kind.GOAL, g.getId(), g.getTitle());
        p.setAuthor(g.getMentee());
        posts.save(p);
    }

    @Transactional
    public void achievementAwarded(Achievement a) {
        Post p = milestone(Post.Kind.ACHIEVEMENT, a.getId(), a.getTitle());
        p.setAuthor(a.getMentee());
        p.setHighlightIcon(a.getIcon());
        p.setHighlightBy(a.getMentor());
        posts.save(p);
    }

    @Transactional
    public void rename(Post.Kind kind, Long sourceId, String title) {
        for (Post p : posts.findByKindAndSourceId(kind, sourceId)) p.setHighlightTitle(title);
    }

    @Transactional
    public void remove(Post.Kind kind, Long sourceId) {
        for (Post p : posts.findByKindAndSourceId(kind, sourceId)) {
            comments.deleteRepliesOfPost(p.getId());
            comments.deleteByPost(p.getId());
            posts.delete(p);
        }
    }

    private static Post milestone(Post.Kind kind, Long sourceId, String title) {
        Post p = new Post();
        p.setKind(kind);
        p.setSourceId(sourceId);
        p.setHighlightTitle(title);
        p.setContent("");
        p.setVisibility(Post.Visibility.PUBLIC);
        return p;
    }
}
