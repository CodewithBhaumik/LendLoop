package com.lendloop.deal;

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

/**
 * A <b>simulated</b> payment belonging to a rental or a sale. LendLoop records amounts,
 * statuses and receipts; no real UPI or bank transfer takes place.
 */
@Entity
@Table(name = "payments")
public class Payment {

    public enum Purpose { SALE_PRICE, RENTAL_FEE, SECURITY_DEPOSIT, LATE_FEE, DAMAGE_CHARGE, DEPOSIT_REFUND }

    public enum Method { SIMULATED_UPI, CASH, DEPOSIT_ADJUSTMENT }

    public enum Status { PENDING, PAID, REFUNDED, DISPUTED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String receiptNo;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rental_id")
    private Rental rental;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    private Sale sale;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payer_id")
    private User payer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payee_id")
    private User payee;
    @Enumerated(EnumType.STRING)
    private Purpose purpose;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private Method method;
    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;
    private String reference;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime paidAt;

    protected Payment() {
    }

    private Payment(Rental rental, Sale sale, User payer, User payee, Purpose purpose, BigDecimal amount) {
        this.rental = rental;
        this.sale = sale;
        this.payer = payer;
        this.payee = payee;
        this.purpose = purpose;
        this.amount = amount;
    }

    public static Payment forRental(Rental rental, User payer, User payee, Purpose purpose, BigDecimal amount) {
        return new Payment(rental, null, payer, payee, purpose, amount);
    }

    public static Payment forSale(Sale sale, User payer, User payee, BigDecimal amount) {
        return new Payment(null, sale, payer, payee, Purpose.SALE_PRICE, amount);
    }

    /** Records the payment as settled. The receipt number is assigned once the row has an id. */
    public void markPaid(Method how, String ref) {
        this.status = Status.PAID;
        this.method = how;
        this.reference = ref;
        this.paidAt = LocalDateTime.now();
    }

    /** Receipt numbers come from the payment id, so they are unique: LL-2026-000042. */
    public void assignReceipt() {
        if (receiptNo == null && id != null && paidAt != null) {
            receiptNo = String.format("LL-%d-%06d", paidAt.getYear(), id);
        }
    }

    public Long getId() { return id; }
    public String getReceiptNo() { return receiptNo; }
    public Rental getRental() { return rental; }
    public Sale getSale() { return sale; }
    public User getPayer() { return payer; }
    public User getPayee() { return payee; }
    public Purpose getPurpose() { return purpose; }
    public BigDecimal getAmount() { return amount; }
    public Method getMethod() { return method; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getReference() { return reference; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
}
