package com.outliers.service;

import com.outliers.model.Achievement;
import com.outliers.model.Goal;
import com.outliers.model.Post;
import com.outliers.repository.CommentRepository;
import com.outliers.repository.PostRepository;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.PostVisibility;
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
        if (!posts.findByKindAndSourceId(PostKind.GOAL, g.getId()).isEmpty()) return;
        Post p = milestone(PostKind.GOAL, g.getId(), g.getTitle());
        p.setAuthor(g.getMentee());
        posts.save(p);
    }

    @Transactional
    public void achievementAwarded(Achievement a) {
        Post p = milestone(PostKind.ACHIEVEMENT, a.getId(), a.getTitle());
        p.setAuthor(a.getMentee());
        p.setHighlightIcon(a.getIcon());
        p.setHighlightBy(a.getMentor());
        posts.save(p);
    }

    @Transactional
    public void rename(PostKind kind, Long sourceId, String title) {
        for (Post p : posts.findByKindAndSourceId(kind, sourceId)) p.setHighlightTitle(title);
    }

    @Transactional
    public void remove(PostKind kind, Long sourceId) {
        for (Post p : posts.findByKindAndSourceId(kind, sourceId)) {
            comments.deleteRepliesOfPost(p.getId());
            comments.deleteByPost(p.getId());
            posts.delete(p);
        }
    }

    private static Post milestone(PostKind kind, Long sourceId, String title) {
        Post p = new Post();
        p.setKind(kind);
        p.setSourceId(sourceId);
        p.setHighlightTitle(title);
        p.setContent("");
        p.setVisibility(PostVisibility.PUBLIC);
        return p;
    }
}
