package com.lendloop.dao;

import com.lendloop.model.RiskFlag;
import com.lendloop.model.RiskIndicator;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * Raw activity numbers for the Trust &amp; Safety risk indicators, and the stored flags.
 * The queries only count facts; turning them into explained flags is done by RiskService.
 */
public class RiskDao extends BaseDao {

    /** Complaints about a student or their listings (dismissed cases excluded, last 180 days). */
    public record ComplaintStats(int userId, int total, int complainants, int upheld, int open, int misleading,
                                 int misleadingUpheld, String sampleItem) {
    }

    /** Agreed deals the student cancelled, out of all agreed deals (last 90 days). */
    public record CancellationStats(int userId, int cancelled, int agreed) {
    }

    /** Deals that ended in a payment dispute or a deal-related complaint against the student. */
    public record DisputeStats(int userId, int disputedDeals) {
    }

    /** Overdue and late returns as a renter / borrower. */
    public record ReturnStats(int userId, int overdueNow, int maxDaysOverdue, int lateReturns) {
    }

    /** Live listings duplicated by the same owner, or copied word-for-word from another account. */
    public record DuplicateStats(int userId, int sameOwner, int copied, String sampleTitle) {
    }

    /** Five-star reviews one reviewer gave one reviewee, and whether they were returned. */
    public record RatingStats(int userId, int reviewerId, String reviewerName, int fiveStars, int totalReviews,
                              int reciprocated) {
    }

    /** Accounts registered with the same phone number. */
    public record SharedPhone(int userId, int others, String otherNames) {
    }

    public List<ComplaintStats> complaintStats() {
        return query("SELECT x.user_id, COUNT(*) AS total, COUNT(DISTINCT x.complainant_id) AS complainants, "
                        + "SUM(x.outcome = 'UPHELD') AS upheld, SUM(x.status IN ('OPEN','UNDER_REVIEW','AWAITING_INFO')) AS open_cases, "
                        + "SUM(x.category IN ('FAKE_LISTING','MISLEADING_DESCRIPTION')) AS misleading, "
                        + "SUM(x.category IN ('FAKE_LISTING','MISLEADING_DESCRIPTION') AND x.outcome = 'UPHELD') AS misleading_upheld, "
                        + "MAX(x.title) AS sample_item "
                        + "FROM (SELECT c.*, COALESCE(c.reported_user_id, i.owner_id) AS user_id, i.title "
                        + "      FROM complaints c LEFT JOIN items i ON i.item_id = c.item_id "
                        + "      WHERE c.status <> 'DISMISSED' AND c.created_at > NOW() - INTERVAL 180 DAY) x "
                        + "JOIN users u ON u.user_id = x.user_id AND u.role = 'STUDENT' "
                        + "GROUP BY x.user_id",
                rs -> new ComplaintStats(rs.getInt("user_id"), rs.getInt("total"), rs.getInt("complainants"),
                        rs.getInt("upheld"), rs.getInt("open_cases"), rs.getInt("misleading"),
                        rs.getInt("misleading_upheld"), rs.getString("sample_item")));
    }

    public List<CancellationStats> cancellationStats() {
        return query("SELECT user_id, SUM(cancelled) AS cancelled, COUNT(*) AS agreed FROM ("
                        + " SELECT t.renter_id AS user_id, (t.status = 'CANCELLED' AND t.cancelled_by = t.renter_id) AS cancelled "
                        + "   FROM rental_transactions t WHERE t.created_at > NOW() - INTERVAL 90 DAY "
                        + " UNION ALL SELECT i.owner_id, (t.status = 'CANCELLED' AND t.cancelled_by = i.owner_id) "
                        + "   FROM rental_transactions t JOIN items i ON i.item_id = t.item_id WHERE t.created_at > NOW() - INTERVAL 90 DAY "
                        + " UNION ALL SELECT s.buyer_id, (s.status = 'CANCELLED' AND s.cancelled_by = s.buyer_id) "
                        + "   FROM sale_transactions s WHERE s.created_at > NOW() - INTERVAL 90 DAY "
                        + " UNION ALL SELECT i.owner_id, (s.status = 'CANCELLED' AND s.cancelled_by = i.owner_id) "
                        + "   FROM sale_transactions s JOIN items i ON i.item_id = s.item_id WHERE s.created_at > NOW() - INTERVAL 90 DAY"
                        + ") d GROUP BY user_id HAVING cancelled > 0",
                rs -> new CancellationStats(rs.getInt("user_id"), rs.getInt("cancelled"), rs.getInt("agreed")));
    }

    public List<DisputeStats> disputeStats() {
        return query("SELECT user_id, COUNT(DISTINCT deal) AS disputed FROM ("
                        + " SELECT c.reported_user_id AS user_id, CONCAT(IF(c.rental_id IS NULL, 'S', 'R'), COALESCE(c.rental_id, c.sale_id)) AS deal "
                        + "   FROM complaints c WHERE c.reported_user_id IS NOT NULL AND c.status <> 'DISMISSED' "
                        + "   AND c.category IN ('NON_RETURN','DAMAGED_ITEM','PAYMENT_DISPUTE') "
                        + "   AND (c.rental_id IS NOT NULL OR c.sale_id IS NOT NULL) "
                        + " UNION ALL SELECT t.renter_id, CONCAT('R', t.rental_id) FROM rental_transactions t "
                        + "   WHERE t.deposit_status = 'DISPUTED' "
                        + ") d GROUP BY user_id",
                rs -> new DisputeStats(rs.getInt("user_id"), rs.getInt("disputed")));
    }

    public List<ReturnStats> returnStats() {
        return query("SELECT t.renter_id AS user_id, "
                        + "SUM(t.status = 'ACTIVE' AND t.end_date < CURDATE()) AS overdue_now, "
                        + "MAX(IF(t.status = 'ACTIVE' AND t.end_date < CURDATE(), DATEDIFF(CURDATE(), t.end_date), 0)) AS max_overdue, "
                        + "SUM(t.status = 'RETURNED' AND DATE(t.returned_at) > t.end_date "
                        + "    AND t.returned_at > NOW() - INTERVAL 180 DAY) AS late_returns "
                        + "FROM rental_transactions t GROUP BY t.renter_id HAVING overdue_now > 0 OR late_returns > 0",
                rs -> new ReturnStats(rs.getInt("user_id"), rs.getInt("overdue_now"), rs.getInt("max_overdue"),
                        rs.getInt("late_returns")));
    }

    public List<DuplicateStats> duplicateStats() {
        return query("SELECT i.owner_id AS user_id, "
                        + "COUNT(DISTINCT IF(j.owner_id = i.owner_id, i.item_id, NULL)) AS same_owner, "
                        + "COUNT(DISTINCT IF(j.owner_id <> i.owner_id, i.item_id, NULL)) AS copied, "
                        + "MAX(i.title) AS sample_title "
                        + "FROM items i JOIN items j ON j.item_id <> i.item_id "
                        + "  AND LOWER(TRIM(j.title)) = LOWER(TRIM(i.title)) "
                        + "  AND (j.owner_id = i.owner_id OR (j.description = i.description AND j.created_at < i.created_at)) "
                        + "WHERE i.status IN ('AVAILABLE','PAUSED','RESERVED') AND j.status <> 'DELETED' "
                        + "GROUP BY i.owner_id",
                rs -> new DuplicateStats(rs.getInt("user_id"), rs.getInt("same_owner"), rs.getInt("copied"),
                        rs.getString("sample_title")));
    }

    public List<RatingStats> ratingStats() {
        return query("SELECT r.reviewee_id AS user_id, r.reviewer_id, u.full_name AS reviewer_name, COUNT(*) AS five_stars, "
                        + "(SELECT COUNT(*) FROM reviews a WHERE a.reviewee_id = r.reviewee_id) AS total_reviews, "
                        + "(SELECT COUNT(*) FROM reviews b WHERE b.reviewer_id = r.reviewee_id AND b.reviewee_id = r.reviewer_id "
                        + "   AND b.rating = 5) AS reciprocated "
                        + "FROM reviews r JOIN users u ON u.user_id = r.reviewer_id "
                        + "WHERE r.rating = 5 GROUP BY r.reviewee_id, r.reviewer_id, u.full_name HAVING five_stars >= 3",
                rs -> new RatingStats(rs.getInt("user_id"), rs.getInt("reviewer_id"), rs.getString("reviewer_name"),
                        rs.getInt("five_stars"), rs.getInt("total_reviews"), rs.getInt("reciprocated")));
    }

    public List<SharedPhone> sharedPhones() {
        return query("SELECT u.user_id, COUNT(o.user_id) AS others, GROUP_CONCAT(o.full_name ORDER BY o.full_name SEPARATOR ', ') AS names "
                        + "FROM users u JOIN users o ON o.user_id <> u.user_id "
                        + "  AND RIGHT(REGEXP_REPLACE(o.phone, '[^0-9]', ''), 10) = RIGHT(REGEXP_REPLACE(u.phone, '[^0-9]', ''), 10) "
                        + "WHERE u.phone IS NOT NULL AND LENGTH(REGEXP_REPLACE(u.phone, '[^0-9]', '')) >= 10 AND u.role = 'STUDENT' "
                        + "GROUP BY u.user_id",
                rs -> new SharedPhone(rs.getInt("user_id"), rs.getInt("others"), rs.getString("names")));
    }

    // ---- stored flags --------------------------------------------------------------------

    private static final String FLAG_SELECT =
            "SELECT f.*, a.full_name AS reviewer_name FROM risk_flags f LEFT JOIN users a ON a.user_id = f.reviewed_by ";

    private static RiskFlag mapFlag(ResultSet rs) throws SQLException {
        return new RiskFlag(rs.getInt("flag_id"), rs.getInt("user_id"),
                enumOf(RiskIndicator.class, rs.getString("indicator")),
                enumOf(RiskIndicator.Severity.class, rs.getString("severity")), rs.getInt("points"),
                rs.getString("evidence"), enumOf(RiskIndicator.FlagStatus.class, rs.getString("status")),
                dateTime(rs, "first_detected_at"), dateTime(rs, "last_detected_at"), nullableInt(rs, "reviewed_by"),
                rs.getString("reviewer_name"), dateTime(rs, "reviewed_at"));
    }

    public List<RiskFlag> findAllFlags() {
        return query(FLAG_SELECT + "ORDER BY f.user_id, f.points DESC", RiskDao::mapFlag);
    }

    public List<RiskFlag> findFlags(int userId) {
        return query(FLAG_SELECT + "WHERE f.user_id = ? ORDER BY f.status IN ('DISMISSED','CLEARED'), f.points DESC",
                RiskDao::mapFlag, userId);
    }

    public List<RiskFlag> lockAllFlags(Connection connection) throws SQLException {
        return query(connection, FLAG_SELECT + "ORDER BY f.flag_id FOR UPDATE", RiskDao::mapFlag);
    }

    public void insertFlag(Connection connection, int userId, RiskIndicator indicator, RiskIndicator.Severity severity, int points,
                           String evidence) throws SQLException {
        insert(connection, "INSERT INTO risk_flags (user_id, indicator, severity, points, evidence) VALUES (?, ?, ?, ?, ?)",
                userId, indicator, severity, points, evidence);
    }

    /** Refreshes a flag with new evidence; {@code reopen} puts a dismissed/cleared flag back in the queue. */
    public void refreshFlag(Connection connection, int flagId, RiskIndicator.Severity severity, int points, String evidence,
                            boolean reopen) throws SQLException {
        update(connection, "UPDATE risk_flags SET severity = ?, points = ?, evidence = ?, last_detected_at = NOW(), "
                        + "status = IF(?, 'OPEN', status), reviewed_by = IF(?, NULL, reviewed_by), reviewed_at = IF(?, NULL, reviewed_at) "
                        + "WHERE flag_id = ?",
                severity, points, evidence, reopen, reopen, reopen, flagId);
    }

    /** The signal no longer holds (e.g. the overdue item came back): clear it automatically. */
    public void clearFlag(Connection connection, int flagId) throws SQLException {
        update(connection, "UPDATE risk_flags SET status = 'CLEARED', last_detected_at = NOW() WHERE flag_id = ? "
                + "AND status IN ('OPEN','REVIEWED')", flagId);
    }

    public int setFlagStatus(Connection connection, int flagId, RiskIndicator.FlagStatus status, int adminId) throws SQLException {
        return update(connection, "UPDATE risk_flags SET status = ?, reviewed_by = ?, reviewed_at = NOW() WHERE flag_id = ?",
                status, adminId, flagId);
    }

    public java.util.Optional<RiskFlag> findFlag(int flagId) {
        return queryOne(FLAG_SELECT + "WHERE f.flag_id = ?", RiskDao::mapFlag, flagId);
    }
}
