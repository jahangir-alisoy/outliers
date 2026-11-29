package com.outliers.repository;

import com.outliers.model.Post;
import com.outliers.util.enums.PostKind;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    @Query("""
            select p from Post p
            where (:authorId is null or p.author.id = :authorId)
            and (p.author.id = :userId
                or p.visibility = com.outliers.util.enums.PostVisibility.PUBLIC
                or (p.visibility = com.outliers.util.enums.PostVisibility.CUSTOM
                    and exists (select v.id from Post p2 join p2.viewers v where p2.id = p.id and v.id = :userId))
                or (p.visibility = com.outliers.util.enums.PostVisibility.CONNECTIONS
                    and exists (select c.id from Connection c
                        where c.status = com.outliers.util.enums.ConnectionStatus.ACTIVE
                        and ((c.userA.id = p.author.id and c.userB.id = :userId)
                            or (c.userB.id = p.author.id and c.userA.id = :userId))))
                or (p.visibility = com.outliers.util.enums.PostVisibility.GROUP
                    and exists (select g.id from MenteeGroup g left join g.members m
                        where g.id = p.group.id and (g.owner.id = :userId or m.id = :userId))))
            order by p.createdAt desc, p.id desc
            """)
    List<Post> findVisible(@Param("userId") Long userId, @Param("authorId") Long authorId, Pageable pageable);

    List<Post> findByKindAndSourceId(PostKind kind, Long sourceId);

    @Modifying
    @Transactional
    @Query(value = "update posts set visibility = 'PRIVATE', group_id = null where group_id = :groupId", nativeQuery = true)
    void detachGroup(@Param("groupId") Long groupId);
}
