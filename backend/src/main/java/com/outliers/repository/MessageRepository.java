package com.outliers.repository;

import com.outliers.model.Message;
import com.outliers.repository.projection.IdCount;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {
    @Query("""
            select m from Message m
            where (m.sender.id = :userId and m.recipient.id = :otherId) or (m.sender.id = :otherId and m.recipient.id = :userId)
            order by m.id desc
            """)
    List<Message> findThread(@Param("userId") Long userId, @Param("otherId") Long otherId, Pageable pageable);

    @Query("""
            select m from Message m
            where ((m.sender.id = :userId and m.recipient.id = :otherId) or (m.sender.id = :otherId and m.recipient.id = :userId))
            and m.id > :afterId
            order by m.id asc
            """)
    List<Message> findThreadAfter(@Param("userId") Long userId, @Param("otherId") Long otherId,
                                  @Param("afterId") Long afterId);

    @Query("select m from Message m where m.sender.id = :userId or m.recipient.id = :userId order by m.id desc")
    List<Message> findRecent(@Param("userId") Long userId, Pageable pageable);

    @Query("""
            select new com.outliers.repository.projection.IdCount(m.sender.id, count(m))
            from Message m where m.recipient.id = :userId and m.readAt is null group by m.sender.id
            """)
    List<IdCount> countUnreadBySender(@Param("userId") Long userId);

    long countByRecipient_IdAndReadAtIsNull(Long recipientId);

    @Modifying
    @Transactional
    @Query("""
            update Message m set m.readAt = :readAt
            where m.recipient.id = :userId and m.sender.id = :otherId and m.readAt is null
            """)
    void markRead(@Param("userId") Long userId, @Param("otherId") Long otherId, @Param("readAt") Instant readAt);
}
