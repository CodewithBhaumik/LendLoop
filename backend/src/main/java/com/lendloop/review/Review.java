package com.lendloop.review;

import com.lendloop.deal.Rental;
import com.lendloop.deal.Sale;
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

/** A 1-5 star rating left after a completed rental, loan or sale (one per person and deal). */
@Entity
@Table(name = "reviews")
public class Review {

    /** The role the reviewed person played in the deal. */
    public enum Role { LENDER, BORROWER, SELLER, BUYER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rental_id")
    private Rental rental;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    private Sale sale;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewee_id")
    private User reviewee;
    @Enumerated(EnumType.STRING)
    @Column(name = "reviewee_role")
    private Role revieweeRole;
    private int rating;
    private String comment;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Review() {
    }

    public Review(Rental rental, Sale sale, User reviewer, User reviewee, Role revieweeRole, int rating, String comment) {
        this.rental = rental;
        this.sale = sale;
        this.reviewer = reviewer;
        this.reviewee = reviewee;
        this.revieweeRole = revieweeRole;
        this.rating = rating;
        this.comment = comment;
    }

    public Long getId() { return id; }
    public Rental getRental() { return rental; }
    public Sale getSale() { return sale; }
    public User getReviewer() { return reviewer; }
    public User getReviewee() { return reviewee; }
    public Role getRevieweeRole() { return revieweeRole; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
