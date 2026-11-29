package com.outliers.service;

import com.outliers.model.Achievement;
import com.outliers.model.Goal;
import com.outliers.model.Post;
import com.outliers.repository.CommentRepository;
import com.outliers.repository.PostRepository;
import com.outliers.util.enums.PostKind;
import com.outliers.util.enums.PostVisibility;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MilestoneService {
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;

    @Transactional
    public void goalAchieved(Goal goal) {
        if (!postRepository.findByKindAndSourceId(PostKind.GOAL, goal.getId()).isEmpty()) {
            return;
        }
        postRepository.save(milestone(PostKind.GOAL, goal.getId(), goal.getTitle())
                .author(goal.getMentee())
                .build());
    }

    @Transactional
    public void achievementAwarded(Achievement achievement) {
        postRepository.save(milestone(PostKind.ACHIEVEMENT, achievement.getId(), achievement.getTitle())
                .author(achievement.getMentee())
                .highlightIcon(achievement.getIcon())
                .highlightBy(achievement.getMentor())
                .build());
    }

    @Transactional
    public void rename(PostKind kind, Long sourceId, String title) {
        postRepository.findByKindAndSourceId(kind, sourceId).forEach(post -> post.setHighlightTitle(title));
    }

    @Transactional
    public void remove(PostKind kind, Long sourceId) {
        for (Post post : postRepository.findByKindAndSourceId(kind, sourceId)) {
            commentRepository.deleteRepliesOfPost(post.getId());
            commentRepository.deleteByPost(post.getId());
            postRepository.delete(post);
        }
    }

    private static Post.PostBuilder milestone(PostKind kind, Long sourceId, String title) {
        return Post.builder()
                .kind(kind)
                .sourceId(sourceId)
                .highlightTitle(title)
                .content("")
                .visibility(PostVisibility.PUBLIC);
    }
}
