package com.lendloop.dao;

import com.lendloop.model.Payment;
import com.lendloop.model.PaymentMethod;
import com.lendloop.model.PaymentPurpose;
import com.lendloop.model.PaymentStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Simulated payments and their receipts. */
public class PaymentDao extends BaseDao {

    private static final String SELECT =
            "SELECT p.*, pr.full_name AS payer_name, pe.full_name AS payee_name, "
                    + "COALESCE(ri.title, si.title) AS item_title "
                    + "FROM payments p "
                    + "JOIN users pr ON pr.user_id = p.payer_id "
                    + "JOIN users pe ON pe.user_id = p.payee_id "
                    + "LEFT JOIN rental_transactions r ON r.rental_id = p.rental_id "
                    + "LEFT JOIN items ri ON ri.item_id = r.item_id "
                    + "LEFT JOIN sale_transactions s ON s.sale_id = p.sale_id "
                    + "LEFT JOIN items si ON si.item_id = s.item_id ";

    private static Payment map(ResultSet rs) throws SQLException {
        Payment p = new Payment();
        p.setId(rs.getInt("payment_id"));
        p.setReceiptNo(rs.getString("receipt_no"));
        p.setRentalId(nullableInt(rs, "rental_id"));
        p.setSaleId(nullableInt(rs, "sale_id"));
        p.setPayerId(rs.getInt("payer_id"));
        p.setPayeeId(rs.getInt("payee_id"));
        p.setPurpose(enumOf(PaymentPurpose.class, rs.getString("purpose")));
        p.setAmount(money(rs, "amount"));
        p.setMethod(enumOf(PaymentMethod.class, rs.getString("method")));
        p.setStatus(enumOf(PaymentStatus.class, rs.getString("status")));
        p.setReference(rs.getString("reference"));
        p.setCreatedAt(dateTime(rs, "created_at"));
        p.setPaidAt(dateTime(rs, "paid_at"));
        p.setPayerName(rs.getString("payer_name"));
        p.setPayeeName(rs.getString("payee_name"));
        p.setItemTitle(rs.getString("item_title"));
        return p;
    }

    /** Creates a pending payment (or an already settled one when {@code method} is given). */
    public int insert(Connection connection, Integer rentalId, Integer saleId, int payerId, int payeeId, PaymentPurpose purpose,
                      BigDecimal amount, PaymentStatus status, PaymentMethod method) throws SQLException {
        int id = insert(connection, "INSERT INTO payments (rental_id, sale_id, payer_id, payee_id, purpose, amount, status, method, "
                        + "paid_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, IF(? = 'PENDING', NULL, NOW()))",
                rentalId, saleId, payerId, payeeId, purpose, amount, status, method, status);
        if (status != PaymentStatus.PENDING && status != PaymentStatus.CANCELLED) {
            assignReceipt(connection, id);
        }
        return id;
    }

    /** Receipt numbers are derived from the payment id, so they are unique: LL-2026-000042. */
    private void assignReceipt(Connection connection, int paymentId) throws SQLException {
        update(connection, "UPDATE payments SET receipt_no = CONCAT('LL-', YEAR(NOW()), '-', LPAD(payment_id, 6, '0')) "
                + "WHERE payment_id = ? AND receipt_no IS NULL", paymentId);
    }

    public Optional<Payment> findById(int paymentId) {
        return queryOne(SELECT + "WHERE p.payment_id = ?", PaymentDao::map, paymentId);
    }

    public Optional<Payment> lock(Connection connection, int paymentId) throws SQLException {
        return queryOne(connection, SELECT + "WHERE p.payment_id = ? FOR UPDATE", PaymentDao::map, paymentId);
    }

    public List<Payment> findByRental(int rentalId) {
        return query(SELECT + "WHERE p.rental_id = ? ORDER BY p.payment_id", PaymentDao::map, rentalId);
    }

    public List<Payment> findBySale(int saleId) {
        return query(SELECT + "WHERE p.sale_id = ? ORDER BY p.payment_id", PaymentDao::map, saleId);
    }

    public List<Payment> lockPendingForRental(Connection connection, int rentalId) throws SQLException {
        return query(connection, SELECT + "WHERE p.rental_id = ? AND p.status = 'PENDING' FOR UPDATE", PaymentDao::map, rentalId);
    }

    public List<Payment> lockPendingForSale(Connection connection, int saleId) throws SQLException {
        return query(connection, SELECT + "WHERE p.sale_id = ? AND p.status = 'PENDING' FOR UPDATE", PaymentDao::map, saleId);
    }

    /** Payment history of one student (as payer or payee), newest first. */
    public List<Payment> findForUser(int userId) {
        return query(SELECT + "WHERE (p.payer_id = ? OR p.payee_id = ?) AND p.status <> 'CANCELLED' "
                + "ORDER BY COALESCE(p.paid_at, p.created_at) DESC, p.payment_id DESC", PaymentDao::map, userId, userId);
    }

    public List<Payment> findAll(PaymentStatus status, String text) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (status != null) {
            sql.append("AND p.status = ? ");
            params.add(status);
        }
        if (text != null && !text.isBlank()) {
            sql.append("AND (p.receipt_no LIKE ? OR pr.full_name LIKE ? OR pe.full_name LIKE ? OR COALESCE(ri.title, si.title) LIKE ?) ");
            String pattern = likePattern(text);
            for (int i = 0; i < 4; i++) {
                params.add(pattern);
            }
        }
        sql.append("ORDER BY p.created_at DESC, p.payment_id DESC");
        return query(sql.toString(), PaymentDao::map, params.toArray());
    }

    public void markPaid(Connection connection, int paymentId, PaymentMethod method, String reference) throws SQLException {
        update(connection, "UPDATE payments SET status = 'PAID', method = ?, reference = ?, paid_at = NOW() WHERE payment_id = ?",
                method, reference, paymentId);
        assignReceipt(connection, paymentId);
    }

    public void setStatus(Connection connection, int paymentId, PaymentStatus status) throws SQLException {
        update(connection, "UPDATE payments SET status = ? WHERE payment_id = ?", status, paymentId);
    }

    /** Cancels every still-pending payment of a deal that was cancelled. */
    public void cancelPending(Connection connection, Integer rentalId, Integer saleId) throws SQLException {
        if (rentalId != null) {
            update(connection, "UPDATE payments SET status = 'CANCELLED' WHERE rental_id = ? AND status = 'PENDING'", rentalId);
        } else {
            update(connection, "UPDATE payments SET status = 'CANCELLED' WHERE sale_id = ? AND status = 'PENDING'", saleId);
        }
    }

    /** Paid money of a deal that should be given back when it is cancelled after payment. */
    public void refundPaid(Connection connection, Integer rentalId, Integer saleId) throws SQLException {
        if (rentalId != null) {
            update(connection, "UPDATE payments SET status = 'REFUNDED' WHERE rental_id = ? AND status = 'PAID' "
                    + "AND purpose IN ('RENTAL_FEE','SECURITY_DEPOSIT')", rentalId);
        } else {
            update(connection, "UPDATE payments SET status = 'REFUNDED' WHERE sale_id = ? AND status = 'PAID'", saleId);
        }
    }

    /** Marks the paid payments of a deal as disputed (e.g. contested deposit deduction). */
    public void markDisputed(Connection connection, Integer rentalId, Integer saleId, PaymentPurpose purpose) throws SQLException {
        if (rentalId != null) {
            update(connection, "UPDATE payments SET status = 'DISPUTED' WHERE rental_id = ? AND purpose = ? AND status = 'PAID'",
                    rentalId, purpose);
        } else {
            update(connection, "UPDATE payments SET status = 'DISPUTED' WHERE sale_id = ? AND purpose = ? AND status = 'PAID'",
                    saleId, purpose);
        }
    }
}
