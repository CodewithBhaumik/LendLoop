package com.lendloop.user;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** How a student was verified, plus the pending e-mail one-time code (stored only as a salted hash). */
@Entity
@Table(name = "student_verifications")
public class StudentVerification {

    public enum Method { EMAIL_OTP, ADMIN_MANUAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
    @Enumerated(EnumType.STRING)
    private Method method;
    private String otpHash;
    private String otpSalt;
    private LocalDateTime otpExpiresAt;
    private int otpAttempts;
    private LocalDateTime otpSentAt;
    private LocalDateTime verifiedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;
    private String notes;
    @Column(updatable = false)
    private LocalDateTime createdAt;

    protected StudentVerification() {
    }

    public StudentVerification(User user) {
        this.user = user;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    /** Stores a fresh code (hash + salt) and resets the attempt counter. */
    public void newCode(String hash, String salt, LocalDateTime expiresAt) {
        this.otpHash = hash;
        this.otpSalt = salt;
        this.otpExpiresAt = expiresAt;
        this.otpAttempts = 0;
        this.otpSentAt = LocalDateTime.now();
    }

    public void clearCode() {
        this.otpHash = null;
        this.otpSalt = null;
        this.otpExpiresAt = null;
    }

    public void recordFailedAttempt() {
        otpAttempts++;
    }

    public void markVerified(Method how, User reviewer, String note) {
        this.method = how;
        this.reviewedBy = reviewer;
        this.notes = note;
        this.verifiedAt = LocalDateTime.now();
        clearCode();
    }

    public void markRejected(User reviewer, String note) {
        this.method = Method.ADMIN_MANUAL;
        this.reviewedBy = reviewer;
        this.notes = note;
        this.verifiedAt = null;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Method getMethod() { return method; }
    public String getOtpHash() { return otpHash; }
    public String getOtpSalt() { return otpSalt; }
    public LocalDateTime getOtpExpiresAt() { return otpExpiresAt; }
    public int getOtpAttempts() { return otpAttempts; }
    public LocalDateTime getOtpSentAt() { return otpSentAt; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public User getReviewedBy() { return reviewedBy; }
    public String getNotes() { return notes; }
}
