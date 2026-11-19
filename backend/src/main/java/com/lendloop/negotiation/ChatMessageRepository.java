package com.lendloop.negotiation;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = {"sender"})
    List<ChatMessage> findByNegotiationIdOrderByCreatedAtAscIdAsc(Long negotiationId);

    /** Marks the other side's messages in a conversation as read. */
    @Modifying
    @Query("update ChatMessage m set m.readAt = :now where m.negotiation.id = :negotiationId "
            + "and m.sender.id <> :readerId and m.readAt is null")
    int markRead(Long negotiationId, Long readerId, LocalDateTime now);

    /** Unread messages across all of the user's conversations (badge in the sidebar). */
    @Query("select count(m) from ChatMessage m where m.sender.id <> :userId and m.readAt is null "
            + "and (m.negotiation.buyer.id = :userId or m.negotiation.listing.owner.id = :userId)")
    long countUnread(Long userId);

    /** The newest message of each conversation. */
    @Query("select m from ChatMessage m where m.id in "
            + "(select max(m2.id) from ChatMessage m2 where m2.negotiation.id in :negotiationIds group by m2.negotiation.id)")
    List<ChatMessage> findLatest(Collection<Long> negotiationIds);

    /** [negotiation id, unread count] pairs for the user. */
    @Query("select m.negotiation.id, count(m) from ChatMessage m where m.negotiation.id in :negotiationIds "
            + "and m.sender.id <> :userId and m.readAt is null group by m.negotiation.id")
    List<Object[]> countUnreadPerConversation(Collection<Long> negotiationIds, Long userId);
}
