package com.lendloop.trust;

import com.lendloop.complaint.Complaint;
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
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/**
 * One entry of the admin audit log. {@code @Immutable} stops Hibernate from ever updating a
 * row, and a database trigger rejects UPDATE and DELETE as well: the log is append-only.
 */
@Entity
@Immutable
@Table(name = "admin_actions")
public class AdminAction {

    public enum Type {
        VERIFY_STUDENT, REJECT_VERIFICATION, MARK_TRUSTED, FLAG_ACCOUNT, OPEN_INVESTIGATION, WARN, RESTRICT_LISTINGS,
        RESTRICT_TRADING, SUSPEND, RESTORE, CONFIRM_VIOLATION, DISMISS_FLAG, START_CASE_REVIEW, REQUEST_INFO,
        RESOLVE_COMPLAINT, DISMISS_COMPLAINT, REMOVE_LISTING, RESTORE_LISTING, CHANGE_ROLE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id")
    private User admin;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_user_id")
    private User targetUser;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "complaint_id")
    private Complaint complaint;
    @Enumerated(EnumType.STRING)
    private Type action;
    private String reason;
    private String details;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected AdminAction() {
    }

    public AdminAction(User admin, User targetUser, Listing listing, Complaint complaint, Type action, String reason,
                       String details) {
        this.admin = admin;
        this.targetUser = targetUser;
        this.listing = listing;
        this.complaint = complaint;
        this.action = action;
        this.reason = reason;
        this.details = details;
    }

    public Long getId() { return id; }
    public User getAdmin() { return admin; }
    public User getTargetUser() { return targetUser; }
    public Listing getListing() { return listing; }
    public Complaint getComplaint() { return complaint; }
    public Type getAction() { return action; }
    public String getReason() { return reason; }
    public String getDetails() { return details; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
