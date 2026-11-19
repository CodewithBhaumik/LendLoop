package com.lendloop.service;

import com.lendloop.dao.NotificationDao;
import com.lendloop.model.Notification;
import com.lendloop.model.NotificationType;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** In-app notifications: creating them (for other services) and reading them (for the UI). */
public class NotificationService {

    private final NotificationDao dao;
    private final Session session;

    public NotificationService(NotificationDao dao, Session session) {
        this.dao = dao;
        this.session = session;
    }

    private static Notification build(int userId, NotificationType type, String title, String message, Notification.Link link) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title.length() > 120 ? title.substring(0, 117) + "..." : title);
        n.setMessage(message.length() > 400 ? message.substring(0, 397) + "..." : message);
        n.setLink(link);
        return n;
    }

    /** Creates a notification inside an existing database transaction. */
    public void notify(Connection connection, int userId, NotificationType type, String title, String message,
                       Notification.Link link) throws SQLException {
        dao.insert(connection, build(userId, type, title, message, link));
    }

    /** Creates a notification on its own. */
    public void notify(int userId, NotificationType type, String title, String message, Notification.Link link) {
        dao.insert(build(userId, type, title, message, link));
    }

    public List<Notification> list(boolean unreadOnly) {
        return dao.findForUser(session.require().getId(), unreadOnly, 200);
    }

    public List<Notification> recent(int limit) {
        return dao.findForUser(session.require().getId(), false, limit);
    }

    public int unreadCount() {
        return dao.countUnread(session.require().getId());
    }

    public int latestId() {
        return dao.findLatestId(session.require().getId());
    }

    public List<Notification> newerThan(int lastSeenId) {
        return dao.findNewerThan(session.require().getId(), lastSeenId);
    }

    public void markRead(int notificationId) {
        dao.markRead(notificationId, session.require().getId());
    }

    public void markAllRead() {
        dao.markAllRead(session.require().getId());
    }

    public void delete(int notificationId) {
        dao.delete(notificationId, session.require().getId());
    }
}
