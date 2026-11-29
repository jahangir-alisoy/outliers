package com.outliers.repo;

import com.outliers.model.Mentorship;
import com.outliers.model.Post;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    /** A post is visible to :me if I wrote it, it is public, I was picked, or I am connected to the author. */
    String VISIBLE = "(p.author.id = :me or p.visibility = :pub"
            + " or (p.visibility = :custom and exists (select v.id from Post p2 join p2.viewers v where p2.id = p.id and v.id = :me))"
            + " or (p.visibility = :conn and exists (select m.id from Mentorship m where m.status = :active and"
            + " ((m.mentor.id = p.author.id and m.mentee.id = :me) or (m.mentee.id = p.author.id and m.mentor.id = :me)))))";

    @Query("select p from Post p where " + VISIBLE + " order by p.createdAt desc, p.id desc")
    List<Post> feedQuery(@Param("me") Long me,
                         @Param("pub") Post.Visibility pub,
                         @Param("custom") Post.Visibility custom,
                         @Param("conn") Post.Visibility conn,
                         @Param("active") Mentorship.Status active,
                         Pageable pageable);

    @Query("select p from Post p where p.author.id = :author and " + VISIBLE + " order by p.createdAt desc, p.id desc")
    List<Post> authorQuery(@Param("me") Long me,
                           @Param("author") Long author,
                           @Param("pub") Post.Visibility pub,
                           @Param("custom") Post.Visibility custom,
                           @Param("conn") Post.Visibility conn,
                           @Param("active") Mentorship.Status active,
                           Pageable pageable);

    default List<Post> feed(Long me, Pageable pageable) {
        return feedQuery(me, Post.Visibility.PUBLIC, Post.Visibility.CUSTOM, Post.Visibility.CONNECTIONS,
                Mentorship.Status.ACTIVE, pageable);
    }

    default List<Post> byAuthor(Long me, Long author, Pageable pageable) {
        return authorQuery(me, author, Post.Visibility.PUBLIC, Post.Visibility.CUSTOM, Post.Visibility.CONNECTIONS,
                Mentorship.Status.ACTIVE, pageable);
    }
}
