package com.lendloop.dao;

import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Data access for the {@code notifications} table. */
public class NotificationDao extends BaseDao {

    private static final String INSERT =
            "INSERT INTO notifications (user_id, type, title, message, item_id, negotiation_id, rental_id, sale_id, complaint_id) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static Notification map(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setId(rs.getInt("notification_id"));
        n.setUserId(rs.getInt("user_id"));
        n.setType(enumOf(NotificationType.class, rs.getString("type")));
        n.setTitle(rs.getString("title"));
        n.setMessage(rs.getString("message"));
        n.setLink(new Notification.Link(nullableInt(rs, "item_id"), nullableInt(rs, "negotiation_id"),
                nullableInt(rs, "rental_id"), nullableInt(rs, "sale_id"), nullableInt(rs, "complaint_id")));
        n.setRead(rs.getBoolean("is_read"));
        n.setCreatedAt(dateTime(rs, "created_at"));
        return n;
    }

    public void insert(Notification n) {
        insert(INSERT, n.getUserId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink().itemId(),
                n.getLink().negotiationId(), n.getLink().rentalId(), n.getLink().saleId(), n.getLink().complaintId());
    }

    /** Inserts as part of a larger database transaction. */
    public void insert(Connection connection, Notification n) throws SQLException {
        insert(connection, INSERT, n.getUserId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink().itemId(),
                n.getLink().negotiationId(), n.getLink().rentalId(), n.getLink().saleId(), n.getLink().complaintId());
    }

    public List<Notification> findForUser(int userId, boolean unreadOnly, int limit) {
        return query("SELECT * FROM notifications WHERE user_id = ? " + (unreadOnly ? "AND is_read = FALSE " : "")
                + "ORDER BY created_at DESC, notification_id DESC LIMIT ?", NotificationDao::map, userId, limit);
    }

    /** Notifications created after the given id; used to pop up toasts for new events. */
    public List<Notification> findNewerThan(int userId, int lastSeenId) {
        return query("SELECT * FROM notifications WHERE user_id = ? AND notification_id > ? ORDER BY notification_id",
                NotificationDao::map, userId, lastSeenId);
    }

    public int findLatestId(int userId) {
        return queryInt("SELECT COALESCE(MAX(notification_id), 0) FROM notifications WHERE user_id = ?", userId);
    }

    public int countUnread(int userId) {
        return queryInt("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = FALSE", userId);
    }

    public void markRead(int notificationId, int userId) {
        update("UPDATE notifications SET is_read = TRUE WHERE notification_id = ? AND user_id = ?", notificationId, userId);
    }

    public void markAllRead(int userId) {
        update("UPDATE notifications SET is_read = TRUE WHERE user_id = ? AND is_read = FALSE", userId);
    }

    public void delete(int notificationId, int userId) {
        update("DELETE FROM notifications WHERE notification_id = ? AND user_id = ?", notificationId, userId);
    }
}
