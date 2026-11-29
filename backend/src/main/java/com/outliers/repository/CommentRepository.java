package com.outliers.repository;

import com.outliers.model.Comment;
import com.outliers.repository.projection.IdCount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByPost_IdOrderByCreatedAtAsc(Long postId);

    long countByPost_Id(Long postId);

    @Query("""
            select new com.outliers.repository.projection.IdCount(c.post.id, count(c))
            from Comment c where c.post.id in :postIds group by c.post.id
            """)
    List<IdCount> countByPostIds(@Param("postIds") Collection<Long> postIds);

    @Modifying
    @Transactional
    @Query("delete from Comment c where c.parent.id = :commentId")
    void deleteReplies(@Param("commentId") Long commentId);

    @Modifying
    @Transactional
    @Query("delete from Comment c where c.post.id = :postId and c.parent is not null")
    void deleteRepliesOfPost(@Param("postId") Long postId);

    @Modifying
    @Transactional
    @Query("delete from Comment c where c.post.id = :postId")
    void deleteByPost(@Param("postId") Long postId);
}
