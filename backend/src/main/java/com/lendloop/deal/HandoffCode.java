package com.lendloop.deal;

import com.lendloop.user.User;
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
 * A single-use QR handoff code. The customer (borrower, renter or buyer) shows it and the owner
 * scans it: PICKUP and RETURN belong to a rental, HANDOFF to a sale.
 */
@Entity
@Table(name = "handoff_codes")
public class HandoffCode {

    public enum Purpose { PICKUP, RETURN, HANDOFF }

    public enum Status { PENDING, VERIFIED, REVOKED }

    public static final String PAYLOAD_PREFIX = "LENDLOOP";
    /** Unambiguous characters only (no 0/O, 1/I), so codes are easy to read out and type. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

    /** A random 12-character token (32^12 possibilities). */
    public static String randomToken() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rental_id")
    private Rental rental;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    private Sale sale;
    @Enumerated(EnumType.STRING)
    private Purpose purpose;
    private String token;
    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;
    private LocalDateTime generatedAt = LocalDateTime.now();
    private LocalDateTime verifiedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private User verifiedBy;

    protected HandoffCode() {
    }

    public HandoffCode(Rental rental, Sale sale, Purpose purpose, String token) {
        this.rental = rental;
        this.sale = sale;
        this.purpose = purpose;
        this.token = token;
    }

    /** Text encoded in the QR image, e.g. {@code LENDLOOP:PICKUP:K7QX2MPA9DHT}. */
    public String getPayload() {
        return PAYLOAD_PREFIX + ":" + purpose.name() + ":" + token;
    }

    /** Token grouped for typing: K7QX-2MPA-9DHT. */
    public String getDisplayCode() {
        return token.substring(0, 4) + "-" + token.substring(4, 8) + "-" + token.substring(8);
    }

    public void markVerified(User by) {
        status = Status.VERIFIED;
        verifiedAt = LocalDateTime.now();
        verifiedBy = by;
    }

    public void revoke() {
        if (status == Status.PENDING) {
            status = Status.REVOKED;
        }
    }

    public Long getId() { return id; }
    public Rental getRental() { return rental; }
    public Sale getSale() { return sale; }
    public Purpose getPurpose() { return purpose; }
    public String getToken() { return token; }
    public Status getStatus() { return status; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public User getVerifiedBy() { return verifiedBy; }
}
