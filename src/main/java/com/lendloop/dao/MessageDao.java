package com.lendloop.dao;

import com.lendloop.model.ChatMessage;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Chat messages inside negotiations. */
public class MessageDao extends BaseDao {

    public int insert(Connection connection, int negotiationId, int senderId, String body) throws SQLException {
        return insert(connection, "INSERT INTO messages (negotiation_id, sender_id, body) VALUES (?, ?, ?)",
                negotiationId, senderId, body);
    }

    public List<ChatMessage> findByNegotiation(int negotiationId) {
        return query("SELECT m.*, u.full_name FROM messages m JOIN users u ON u.user_id = m.sender_id "
                + "WHERE m.negotiation_id = ? ORDER BY m.created_at, m.message_id", rs -> {
                    ChatMessage m = new ChatMessage();
                    m.setId(rs.getInt("message_id"));
                    m.setNegotiationId(rs.getInt("negotiation_id"));
                    m.setSenderId(rs.getInt("sender_id"));
                    m.setSenderName(rs.getString("full_name"));
                    m.setBody(rs.getString("body"));
                    m.setCreatedAt(dateTime(rs, "created_at"));
                    m.setReadAt(dateTime(rs, "read_at"));
                    return m;
                }, negotiationId);
    }

    /** Marks the other party's messages in a conversation as read. */
    public void markRead(int negotiationId, int readerId) {
        update("UPDATE messages SET read_at = NOW() WHERE negotiation_id = ? AND sender_id <> ? AND read_at IS NULL",
                negotiationId, readerId);
    }

    /** Unread messages across all of the user's conversations (sidebar badge). */
    public int countUnread(int userId) {
        return queryInt("SELECT COUNT(*) FROM messages m JOIN negotiations n ON n.negotiation_id = m.negotiation_id "
                        + "JOIN items i ON i.item_id = n.item_id "
                        + "WHERE m.sender_id <> ? AND m.read_at IS NULL AND (n.buyer_id = ? OR i.owner_id = ?)",
                userId, userId, userId);
    }
}
