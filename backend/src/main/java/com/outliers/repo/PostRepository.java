package com.outliers.repo;

import com.outliers.model.Connection;
import com.outliers.model.Post;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    String VISIBLE = "(p.author.id = :me or p.visibility = :pub"
            + " or (p.visibility = :custom and exists (select v.id from Post p2 join p2.viewers v where p2.id = p.id and v.id = :me))"
            + " or (p.visibility = :conn and exists (select c.id from Connection c where c.status = :active and"
            + " ((c.userA.id = p.author.id and c.userB.id = :me) or (c.userB.id = p.author.id and c.userA.id = :me))))"
            + " or (p.visibility = :grp and exists (select g.id from MenteeGroup g left join g.members m"
            + " where g.id = p.group.id and (g.owner.id = :me or m.id = :me))))";

    @Query("select p from Post p where " + VISIBLE + " order by p.createdAt desc, p.id desc")
    List<Post> feedQuery(@Param("me") Long me,
                         @Param("pub") Post.Visibility pub,
                         @Param("custom") Post.Visibility custom,
                         @Param("conn") Post.Visibility conn,
                         @Param("grp") Post.Visibility grp,
                         @Param("active") Connection.Status active,
                         Pageable pageable);

    @Query("select p from Post p where p.author.id = :author and " + VISIBLE + " order by p.createdAt desc, p.id desc")
    List<Post> authorQuery(@Param("me") Long me,
                           @Param("author") Long author,
                           @Param("pub") Post.Visibility pub,
                           @Param("custom") Post.Visibility custom,
                           @Param("conn") Post.Visibility conn,
                           @Param("grp") Post.Visibility grp,
                           @Param("active") Connection.Status active,
                           Pageable pageable);

    List<Post> findByKindAndSourceId(Post.Kind kind, Long sourceId);

    @Modifying
    @Transactional
    @Query(value = "update posts set visibility = 'PRIVATE', group_id = null where group_id = :groupId", nativeQuery = true)
    void detachGroup(@Param("groupId") Long groupId);

    default List<Post> feed(Long me, Pageable pageable) {
        return feedQuery(me, Post.Visibility.PUBLIC, Post.Visibility.CUSTOM, Post.Visibility.CONNECTIONS,
                Post.Visibility.GROUP, Connection.Status.ACTIVE, pageable);
    }

    default List<Post> byAuthor(Long me, Long author, Pageable pageable) {
        return authorQuery(me, author, Post.Visibility.PUBLIC, Post.Visibility.CUSTOM, Post.Visibility.CONNECTIONS,
                Post.Visibility.GROUP, Connection.Status.ACTIVE, pageable);
    }
}
