package com.makersacademy.acebook.repository;

import com.makersacademy.acebook.model.Message;
import com.makersacademy.acebook.model.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    interface UnreadCount {
        Long getSenderId();
        Long getUnread();
    }

    @Query("""
            select m.sender.id as senderId, count(m) as unread from Message m
            where m.recipient = :recipient and m.readAt is null
            group by m.sender.id
            """)
    List<UnreadCount> countUnreadBySender(@Param("recipient") User recipient);

    @Query("""
            select m from Message m
            where (m.sender = :a and m.recipient = :b)
               or (m.sender = :b and m.recipient = :a)
            order by m.id desc
            """)
    List<Message> findConversation(@Param("a") User a, @Param("b") User b, Pageable pageable);

    @Modifying
    @Transactional
    @Query("""
            update Message m set m.readAt = :now
            where m.sender = :sender and m.recipient = :recipient
              and m.readAt is null and m.id <= :upToId
            """)
    int markRead(@Param("sender") User sender, @Param("recipient") User recipient,
                 @Param("upToId") Long upToId, @Param("now") Instant now);
}