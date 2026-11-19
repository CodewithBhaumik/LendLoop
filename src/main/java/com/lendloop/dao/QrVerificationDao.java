package com.lendloop.dao;

import com.lendloop.model.QrPurpose;
import com.lendloop.model.QrStatus;
import com.lendloop.model.QrVerification;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Data access for the {@code qr_verifications} table. */
public class QrVerificationDao extends BaseDao {

    private static QrVerification map(ResultSet rs) throws SQLException {
        QrVerification q = new QrVerification();
        q.setId(rs.getInt("qr_id"));
        q.setRentalId(nullableInt(rs, "rental_id"));
        q.setSaleId(nullableInt(rs, "sale_id"));
        q.setPurpose(enumOf(QrPurpose.class, rs.getString("purpose")));
        q.setToken(rs.getString("token"));
        q.setStatus(enumOf(QrStatus.class, rs.getString("status")));
        q.setGeneratedAt(dateTime(rs, "generated_at"));
        q.setVerifiedAt(dateTime(rs, "verified_at"));
        q.setVerifiedBy(nullableInt(rs, "verified_by"));
        return q;
    }

    public void insertForRental(Connection connection, int rentalId, QrPurpose purpose, String token) throws SQLException {
        insert(connection, "INSERT INTO qr_verifications (rental_id, purpose, token, status) VALUES (?, ?, ?, 'PENDING')",
                rentalId, purpose, token);
    }

    public void insertForSale(Connection connection, int saleId, String token) throws SQLException {
        insert(connection, "INSERT INTO qr_verifications (sale_id, purpose, token, status) VALUES (?, 'HANDOFF', ?, 'PENDING')",
                saleId, token);
    }

    public boolean tokenExists(Connection connection, String token) throws SQLException {
        return queryInt(connection, "SELECT COUNT(*) FROM qr_verifications WHERE token = ?", token) > 0;
    }

    /** Finds a code and locks it, so the same code cannot be accepted twice concurrently. */
    public Optional<QrVerification> lockByToken(Connection connection, String token) throws SQLException {
        return queryOne(connection, "SELECT * FROM qr_verifications WHERE token = ? FOR UPDATE", QrVerificationDao::map, token);
    }

    public Optional<QrVerification> findByToken(String token) {
        return queryOne("SELECT * FROM qr_verifications WHERE token = ?", QrVerificationDao::map, token);
    }

    public Optional<QrVerification> findForRental(int rentalId, QrPurpose purpose) {
        return queryOne("SELECT * FROM qr_verifications WHERE rental_id = ? AND purpose = ?",
                QrVerificationDao::map, rentalId, purpose);
    }

    public Optional<QrVerification> findForSale(int saleId) {
        return queryOne("SELECT * FROM qr_verifications WHERE sale_id = ? AND purpose = 'HANDOFF'", QrVerificationDao::map, saleId);
    }

    public void markVerified(Connection connection, int qrId, int verifiedBy) throws SQLException {
        update(connection, "UPDATE qr_verifications SET status = 'VERIFIED', verified_at = NOW(), verified_by = ? "
                + "WHERE qr_id = ? AND status = 'PENDING'", verifiedBy, qrId);
    }

    public void revokePendingForRental(Connection connection, int rentalId) throws SQLException {
        update(connection, "UPDATE qr_verifications SET status = 'REVOKED' WHERE rental_id = ? AND status = 'PENDING'", rentalId);
    }

    public void revokePendingForSale(Connection connection, int saleId) throws SQLException {
        update(connection, "UPDATE qr_verifications SET status = 'REVOKED' WHERE sale_id = ? AND status = 'PENDING'", saleId);
    }

    /** Handoffs this user verified recently (shown on the QR screen). */
    public List<QrVerification> findRecentVerifiedBy(int userId, int limit) {
        return query("SELECT q.*, COALESCE(ri.title, si.title) AS item_title, COALESCE(ru.full_name, bu.full_name) AS customer_name "
                        + "FROM qr_verifications q "
                        + "LEFT JOIN rental_transactions r ON r.rental_id = q.rental_id "
                        + "LEFT JOIN items ri ON ri.item_id = r.item_id "
                        + "LEFT JOIN users ru ON ru.user_id = r.renter_id "
                        + "LEFT JOIN sale_transactions s ON s.sale_id = q.sale_id "
                        + "LEFT JOIN items si ON si.item_id = s.item_id "
                        + "LEFT JOIN users bu ON bu.user_id = s.buyer_id "
                        + "WHERE q.verified_by = ? AND q.status = 'VERIFIED' ORDER BY q.verified_at DESC LIMIT ?",
                rs -> {
                    QrVerification q = map(rs);
                    q.setItemTitle(rs.getString("item_title"));
                    q.setCustomerName(rs.getString("customer_name"));
                    return q;
                }, userId, limit);
    }
}
