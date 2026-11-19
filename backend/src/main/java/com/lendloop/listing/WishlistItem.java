package com.lendloop.listing;

import com.lendloop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A listing a student saved (the heart button). */
@Entity
@Table(name = "wishlist_items")
public class WishlistItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected WishlistItem() {
    }

    public WishlistItem(User user, Listing listing) {
        this.user = user;
        this.listing = listing;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Listing getListing() { return listing; }
}
