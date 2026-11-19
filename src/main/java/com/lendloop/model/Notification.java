package com.lendloop.model;

import java.time.LocalDateTime;

/** An in-app notification. The optional links tell the UI where "Open" should go. */
public class Notification {

    private int id;
    private int userId;
    private NotificationType type;
    private String title;
    private String message;
    private Link link = Link.NONE;
    private boolean read;
    private LocalDateTime createdAt;

    /** What a notification points at (at most one of these is set). */
    public record Link(Integer itemId, Integer negotiationId, Integer rentalId, Integer saleId, Integer complaintId) {
        public static final Link NONE = new Link(null, null, null, null, null);

        public static Link item(int id) {
            return new Link(id, null, null, null, null);
        }

        public static Link negotiation(int id) {
            return new Link(null, id, null, null, null);
        }

        public static Link rental(int id) {
            return new Link(null, null, id, null, null);
        }

        public static Link sale(int id) {
            return new Link(null, null, null, id, null);
        }

        public static Link complaint(int id) {
            return new Link(null, null, null, null, id);
        }
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Link getLink() {
        return link;
    }

    public void setLink(Link link) {
        this.link = link == null ? Link.NONE : link;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
