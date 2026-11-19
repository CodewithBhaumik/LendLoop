package com.lendloop.trust;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Raw activity numbers behind the Trust &amp; Safety indicators. These queries only count
 * facts; turning them into explained flags is done by {@link TrustSafetyService}.
 */
@Component
public class RiskQueries {

    /** Complaints about a student or their listings (dismissed excluded, last 180 days). */
    public record ComplaintStats(long userId, int total, int complainants, int upheld, int open, int misleading,
                                 int misleadingUpheld, String sampleItem) {
    }

    /** Agreed deals the student cancelled, out of all their agreed deals (last 90 days). */
    public record CancellationStats(long userId, int cancelled, int agreed) {
    }

    /** Deals that ended in a payment, damage or non-return dispute against the student. */
    public record DisputeStats(long userId, int disputedDeals) {
    }

    /** Overdue and late returns as a renter or borrower. */
    public record ReturnStats(long userId, int overdueNow, int maxDaysOverdue, int lateReturns) {
    }

    /** Live listings duplicated by the same owner, or copied word for word from another account. */
    public record DuplicateStats(long userId, int sameOwner, int copied, String sampleTitle) {
    }

    /** Five-star reviews from one reviewer, and whether they were returned. */
    public record RatingStats(long userId, long reviewerId, String reviewerName, int fiveStars, int totalReviews, int reciprocated) {
    }

    /** Accounts registered with the same phone number. */
    public record SharedPhone(long userId, int others, String otherNames) {
    }

    private final JdbcTemplate jdbc;

    public RiskQueries(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ComplaintStats> complaints() {
        return jdbc.query("""
                SELECT x.user_id, COUNT(*) AS total, COUNT(DISTINCT x.complainant_id) AS complainants,
                       COUNT(*) FILTER (WHERE x.outcome = 'UPHELD') AS upheld,
                       COUNT(*) FILTER (WHERE x.status IN ('OPEN', 'UNDER_REVIEW', 'AWAITING_INFO')) AS open_cases,
                       COUNT(*) FILTER (WHERE x.category IN ('FAKE_LISTING', 'MISLEADING_DESCRIPTION')) AS misleading,
                       COUNT(*) FILTER (WHERE x.category IN ('FAKE_LISTING', 'MISLEADING_DESCRIPTION') AND x.outcome = 'UPHELD')
                           AS misleading_upheld,
                       MAX(x.title) AS sample_item
                FROM (SELECT c.complainant_id, c.outcome, c.status, c.category, l.title,
                             COALESCE(c.reported_user_id, l.owner_id) AS user_id
                      FROM complaints c LEFT JOIN listings l ON l.id = c.listing_id
                      WHERE c.status <> 'DISMISSED' AND c.created_at > LOCALTIMESTAMP - INTERVAL '180 days') x
                JOIN users u ON u.id = x.user_id AND u.role = 'STUDENT'
                GROUP BY x.user_id""",
                (rs, i) -> new ComplaintStats(rs.getLong("user_id"), rs.getInt("total"), rs.getInt("complainants"),
                        rs.getInt("upheld"), rs.getInt("open_cases"), rs.getInt("misleading"), rs.getInt("misleading_upheld"),
                        rs.getString("sample_item")));
    }

    public List<CancellationStats> cancellations() {
        return jdbc.query("""
                SELECT user_id, SUM(cancelled) AS cancelled, COUNT(*) AS agreed FROM (
                    SELECT r.renter_id AS user_id,
                           CASE WHEN r.status = 'CANCELLED' AND r.cancelled_by = r.renter_id THEN 1 ELSE 0 END AS cancelled
                    FROM rentals r WHERE r.created_at > LOCALTIMESTAMP - INTERVAL '90 days'
                    UNION ALL
                    SELECT l.owner_id, CASE WHEN r.status = 'CANCELLED' AND r.cancelled_by = l.owner_id THEN 1 ELSE 0 END
                    FROM rentals r JOIN listings l ON l.id = r.listing_id WHERE r.created_at > LOCALTIMESTAMP - INTERVAL '90 days'
                    UNION ALL
                    SELECT s.buyer_id, CASE WHEN s.status = 'CANCELLED' AND s.cancelled_by = s.buyer_id THEN 1 ELSE 0 END
                    FROM sales s WHERE s.created_at > LOCALTIMESTAMP - INTERVAL '90 days'
                    UNION ALL
                    SELECT l.owner_id, CASE WHEN s.status = 'CANCELLED' AND s.cancelled_by = l.owner_id THEN 1 ELSE 0 END
                    FROM sales s JOIN listings l ON l.id = s.listing_id WHERE s.created_at > LOCALTIMESTAMP - INTERVAL '90 days'
                ) d GROUP BY user_id HAVING SUM(cancelled) > 0""",
                (rs, i) -> new CancellationStats(rs.getLong("user_id"), rs.getInt("cancelled"), rs.getInt("agreed")));
    }

    public List<DisputeStats> disputes() {
        return jdbc.query("""
                SELECT user_id, COUNT(DISTINCT deal) AS disputed FROM (
                    SELECT c.reported_user_id AS user_id,
                           CASE WHEN c.rental_id IS NOT NULL THEN 'R' || c.rental_id ELSE 'S' || c.sale_id END AS deal
                    FROM complaints c
                    WHERE c.reported_user_id IS NOT NULL AND c.status <> 'DISMISSED'
                      AND c.category IN ('NON_RETURN', 'DAMAGED_ITEM', 'PAYMENT_DISPUTE')
                      AND (c.rental_id IS NOT NULL OR c.sale_id IS NOT NULL)
                    UNION ALL
                    SELECT r.renter_id, 'R' || r.id FROM rentals r WHERE r.deposit_status = 'DISPUTED'
                ) d GROUP BY user_id""",
                (rs, i) -> new DisputeStats(rs.getLong("user_id"), rs.getInt("disputed")));
    }

    public List<ReturnStats> returns() {
        return jdbc.query("""
                SELECT r.renter_id AS user_id,
                       COUNT(*) FILTER (WHERE r.status = 'ACTIVE' AND r.end_date < CURRENT_DATE) AS overdue_now,
                       COALESCE(MAX(CURRENT_DATE - r.end_date) FILTER (WHERE r.status = 'ACTIVE' AND r.end_date < CURRENT_DATE), 0)
                           AS max_overdue,
                       COUNT(*) FILTER (WHERE r.status = 'RETURNED' AND CAST(r.returned_at AS DATE) > r.end_date
                                          AND r.returned_at > LOCALTIMESTAMP - INTERVAL '180 days') AS late_returns
                FROM rentals r
                GROUP BY r.renter_id""",
                (rs, i) -> new ReturnStats(rs.getLong("user_id"), rs.getInt("overdue_now"), rs.getInt("max_overdue"),
                        rs.getInt("late_returns")))
                .stream().filter(r -> r.overdueNow() > 0 || r.lateReturns() > 0).toList();
    }

    public List<DuplicateStats> duplicates() {
        return jdbc.query("""
                SELECT i.owner_id AS user_id,
                       COUNT(DISTINCT i.id) FILTER (WHERE j.owner_id = i.owner_id) AS same_owner,
                       COUNT(DISTINCT i.id) FILTER (WHERE j.owner_id <> i.owner_id) AS copied,
                       MAX(i.title) AS sample_title
                FROM listings i
                JOIN listings j ON j.id <> i.id AND LOWER(TRIM(j.title)) = LOWER(TRIM(i.title))
                     AND (j.owner_id = i.owner_id OR (j.description = i.description AND j.created_at < i.created_at))
                WHERE i.status IN ('AVAILABLE', 'PAUSED', 'RESERVED') AND j.status <> 'DELETED'
                GROUP BY i.owner_id""",
                (rs, i) -> new DuplicateStats(rs.getLong("user_id"), rs.getInt("same_owner"), rs.getInt("copied"),
                        rs.getString("sample_title")));
    }

    public List<RatingStats> ratings() {
        return jdbc.query("""
                SELECT r.reviewee_id AS user_id, r.reviewer_id, u.full_name AS reviewer_name, COUNT(*) AS five_stars,
                       (SELECT COUNT(*) FROM reviews a WHERE a.reviewee_id = r.reviewee_id) AS total_reviews,
                       (SELECT COUNT(*) FROM reviews b WHERE b.reviewer_id = r.reviewee_id AND b.reviewee_id = r.reviewer_id
                          AND b.rating = 5) AS reciprocated
                FROM reviews r JOIN users u ON u.id = r.reviewer_id
                WHERE r.rating = 5
                GROUP BY r.reviewee_id, r.reviewer_id, u.full_name
                HAVING COUNT(*) >= 3""",
                (rs, i) -> new RatingStats(rs.getLong("user_id"), rs.getLong("reviewer_id"), rs.getString("reviewer_name"),
                        rs.getInt("five_stars"), rs.getInt("total_reviews"), rs.getInt("reciprocated")));
    }

    public List<SharedPhone> sharedPhones() {
        return jdbc.query("""
                SELECT u.id AS user_id, COUNT(o.id) AS others, STRING_AGG(o.full_name, ', ' ORDER BY o.full_name) AS names
                FROM users u
                JOIN users o ON o.id <> u.id
                     AND RIGHT(REGEXP_REPLACE(o.phone, '[^0-9]', '', 'g'), 10) = RIGHT(REGEXP_REPLACE(u.phone, '[^0-9]', '', 'g'), 10)
                WHERE u.phone IS NOT NULL AND LENGTH(REGEXP_REPLACE(u.phone, '[^0-9]', '', 'g')) >= 10 AND u.role = 'STUDENT'
                GROUP BY u.id""",
                (rs, i) -> new SharedPhone(rs.getLong("user_id"), rs.getInt("others"), rs.getString("names")));
    }
}
