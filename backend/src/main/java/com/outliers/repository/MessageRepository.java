package com.outliers.repository;

import com.outliers.model.Message;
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
    @Query("select m from Message m where (m.sender.id = :a and m.recipient.id = :b) "
            + "or (m.sender.id = :b and m.recipient.id = :a) order by m.id desc")
    List<Message> thread(@Param("a") Long a, @Param("b") Long b, Pageable pageable);

    @Query("select m from Message m where ((m.sender.id = :a and m.recipient.id = :b) "
            + "or (m.sender.id = :b and m.recipient.id = :a)) and m.id > :after order by m.id asc")
    List<Message> threadAfter(@Param("a") Long a, @Param("b") Long b, @Param("after") Long after);

    @Query("select m from Message m where m.sender.id = :me or m.recipient.id = :me order by m.id desc")
    List<Message> recent(@Param("me") Long me, Pageable pageable);

    @Query("select m.sender.id, count(m) from Message m where m.recipient.id = :me and m.readAt is null group by m.sender.id")
    List<Object[]> unreadBySender(@Param("me") Long me);

    long countByRecipient_IdAndReadAtIsNull(Long recipientId);

    @Modifying
    @Transactional
    @Query("update Message m set m.readAt = :now where m.recipient.id = :me and m.sender.id = :other and m.readAt is null")
    int markRead(@Param("me") Long me, @Param("other") Long other, @Param("now") Instant now);
}
