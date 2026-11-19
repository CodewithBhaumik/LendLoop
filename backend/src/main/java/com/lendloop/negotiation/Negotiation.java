package com.lendloop.negotiation;

import com.lendloop.listing.Listing;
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
 * The conversation between one interested student and a listing's owner. Chat messages and
 * the chain of offers / counter-offers both belong to it.
 */
@Entity
@Table(name = "negotiations")
public class Negotiation {

    /** OPEN = bargaining, AGREED = a deal was made, CLOSED = the listing went to someone else. */
    public enum Status { OPEN, AGREED, CLOSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id")
    private User buyer;
    @Enumerated(EnumType.STRING)
    private Status status = Status.OPEN;
    private LocalDateTime lastActivityAt = LocalDateTime.now();
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Negotiation() {
    }

    public Negotiation(Listing listing, User buyer) {
        this.listing = listing;
        this.buyer = buyer;
    }

    public void touch() {
        lastActivityAt = LocalDateTime.now();
    }

    public boolean isParty(User user) {
        return buyer.getId().equals(user.getId()) || listing.getOwner().getId().equals(user.getId());
    }

    public boolean isOwner(User user) {
        return listing.getOwner().getId().equals(user.getId());
    }

    /** The other person in the conversation. */
    public User otherParty(User user) {
        return isOwner(user) ? buyer : listing.getOwner();
    }

    public Long getId() { return id; }
    public Listing getListing() { return listing; }
    public User getBuyer() { return buyer; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; touch(); }
    public LocalDateTime getLastActivityAt() { return lastActivityAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
