package com.lendloop.deal;

import com.lendloop.listing.Listing;
import com.lendloop.negotiation.Negotiation;
import com.lendloop.negotiation.Offer;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A sale agreed through a negotiation; completed at the QR handoff. */
@Entity
@Table(name = "sales")
public class Sale {

    public enum Status { AWAITING_HANDOFF, COMPLETED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id")
    private User buyer;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "negotiation_id")
    private Negotiation negotiation;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offer_id")
    private Offer offer;
    private BigDecimal listedPrice;
    private BigDecimal agreedPrice;
    @Enumerated(EnumType.STRING)
    private Status status = Status.AWAITING_HANDOFF;
    private LocalDateTime handedOverAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private User cancelledBy;
    private String cancelReason;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Sale() {
    }

    public Sale(Listing listing, User buyer, Negotiation negotiation, Offer offer, BigDecimal agreedPrice) {
        this.listing = listing;
        this.buyer = buyer;
        this.negotiation = negotiation;
        this.offer = offer;
        this.listedPrice = listing.getSalePrice();
        this.agreedPrice = agreedPrice;
    }

    public boolean isBuyer(User user) {
        return buyer.getId().equals(user.getId());
    }

    public boolean isSeller(User user) {
        return listing.getOwner().getId().equals(user.getId());
    }

    public User getSeller() {
        return listing.getOwner();
    }

    public void complete() {
        status = Status.COMPLETED;
        handedOverAt = LocalDateTime.now();
    }

    public void cancel(User by, String reason) {
        status = Status.CANCELLED;
        cancelledBy = by;
        cancelReason = reason;
    }

    public Long getId() { return id; }
    public Listing getListing() { return listing; }
    public User getBuyer() { return buyer; }
    public Negotiation getNegotiation() { return negotiation; }
    public Offer getOffer() { return offer; }
    public BigDecimal getListedPrice() { return listedPrice; }
    public BigDecimal getAgreedPrice() { return agreedPrice; }
    public Status getStatus() { return status; }
    public LocalDateTime getHandedOverAt() { return handedOverAt; }
    public User getCancelledBy() { return cancelledBy; }
    public String getCancelReason() { return cancelReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
