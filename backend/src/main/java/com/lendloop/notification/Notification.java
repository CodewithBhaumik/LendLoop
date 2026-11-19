package com.lendloop.notification;

import com.lendloop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * An in-app notification. The optional ids tell the UI where "Open" leads; they are plain
 * columns (with foreign keys in the database) to keep the entity simple.
 */
@Entity
@Table(name = "notifications")
public class Notification {

    public enum Type {
        OFFER_RECEIVED, OFFER_COUNTERED, OFFER_ACCEPTED, OFFER_REJECTED, OFFER_EXPIRED, OFFER_WITHDRAWN,
        BOOKING_CANCELLED, PAYMENT_DUE, PAYMENT_RECEIVED, PICKUP_CONFIRMED, RETURN_REMINDER, OVERDUE,
        RETURN_CONFIRMED, DEPOSIT_SETTLED, SALE_COMPLETED, REVIEW_RECEIVED, PRICE_DROP, LISTING_EXPIRED,
        LISTING_REMOVED, VERIFICATION, ACCOUNT, COMPLAINT_UPDATE, SYSTEM
    }

    /** Where a notification points (at most one id is set). */
    public record Link(Long listingId, Long negotiationId, Long rentalId, Long saleId, Long complaintId) {
        public static final Link NONE = new Link(null, null, null, null, null);

        public static Link listing(Long id) { return new Link(id, null, null, null, null); }
        public static Link negotiation(Long id) { return new Link(null, id, null, null, null); }
        public static Link rental(Long id) { return new Link(null, null, id, null, null); }
        public static Link sale(Long id) { return new Link(null, null, null, id, null); }
        public static Link complaint(Long id) { return new Link(null, null, null, null, id); }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @Enumerated(EnumType.STRING)
    private Type type;
    private String title;
    private String message;
    private Long listingId;
    private Long negotiationId;
    private Long rentalId;
    private Long saleId;
    private Long complaintId;
    private boolean read;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Notification() {
    }

    public Notification(User user, Type type, String title, String message, Link link) {
        this.user = user;
        this.type = type;
        this.title = title.length() > 120 ? title.substring(0, 117) + "..." : title;
        this.message = message.length() > 400 ? message.substring(0, 397) + "..." : message;
        Link l = link == null ? Link.NONE : link;
        this.listingId = l.listingId();
        this.negotiationId = l.negotiationId();
        this.rentalId = l.rentalId();
        this.saleId = l.saleId();
        this.complaintId = l.complaintId();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Type getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Long getListingId() { return listingId; }
    public Long getNegotiationId() { return negotiationId; }
    public Long getRentalId() { return rentalId; }
    public Long getSaleId() { return saleId; }
    public Long getComplaintId() { return complaintId; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
