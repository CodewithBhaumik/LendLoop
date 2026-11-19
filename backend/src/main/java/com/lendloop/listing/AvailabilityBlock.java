package com.lendloop.listing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Dates the owner made a rentable item unavailable (e.g. "I need it during exams"). */
@Entity
@Table(name = "availability_blocks")
public class AvailabilityBlock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    private LocalDate startDate;
    private LocalDate endDate;
    private String reason;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected AvailabilityBlock() {
    }

    public AvailabilityBlock(Listing listing, LocalDate startDate, LocalDate endDate, String reason) {
        this.listing = listing;
        this.startDate = startDate;
        this.endDate = endDate;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Listing getListing() { return listing; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public String getReason() { return reason; }
}
