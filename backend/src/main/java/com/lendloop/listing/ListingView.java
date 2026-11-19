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

/** One time a student opened a listing (recently viewed, trending, recommendations). */
@Entity
@Table(name = "listing_views")
public class ListingView {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    private LocalDateTime viewedAt = LocalDateTime.now();

    protected ListingView() {
    }

    public ListingView(User user, Listing listing) {
        this.user = user;
        this.listing = listing;
    }

    public Long getId() { return id; }
}
