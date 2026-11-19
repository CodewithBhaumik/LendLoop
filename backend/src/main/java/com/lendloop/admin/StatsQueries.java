package com.lendloop.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Marketplace-wide numbers for the admin overview (read-only SQL). */
@Component
public class StatsQueries {

    public record CategoryCount(String name, String color, long liveListings, long completedDeals) {
    }

    public record DayCount(LocalDate day, long deals) {
    }

    public record TopOwner(Long id, String name, long deals, Double rating) {
    }

    public record Overview(long students, long verifiedStudents, long suspended, long newThisMonth, long activeListings,
                           Map<String, Long> listingsByType, long activeRentals, long overdueRentals, long awaitingHandoff,
                           long pendingOffers, long completedDeals, BigDecimal salesValue, BigDecimal rentalValue,
                           BigDecimal depositsHeld, int averageDiscountPercent, long openComplaints, long accountsNeedingReview,
                           double averageRating, List<CategoryCount> categories, List<DayCount> dealsPerDay,
                           List<TopOwner> topOwners) {
    }

    /** One row of the admin user directory. */
    public record UserRow(Long id, String name, String rollNumber, String email, String department, Integer year, String role,
                          String status, String trustCategory, String verificationStatus, int riskScore, long openComplaints,
                          long liveListings, long completedDeals, Double rating, long reviewCount, boolean demo,
                          java.time.LocalDateTime createdAt, java.time.LocalDateTime lastLoginAt) {
    }

    private final JdbcTemplate jdbc;

    public StatsQueries(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Overview overview(int days) {
        Map<String, Long> byType = new LinkedHashMap<>();
        for (String t : new String[]{"FREE", "RENT", "SALE"}) {
            byType.put(t, 0L);
        }
        jdbc.query("SELECT listing_type, COUNT(*) AS n FROM listings WHERE status = 'AVAILABLE' GROUP BY listing_type",
                rs -> {
                    byType.put(rs.getString("listing_type"), rs.getLong("n"));
                });
        List<CategoryCount> categories = jdbc.query("""
                SELECT c.name, c.color_hex,
                  (SELECT COUNT(*) FROM listings l WHERE l.category_id = c.id AND l.status = 'AVAILABLE') AS live,
                  (SELECT COUNT(*) FROM rentals r JOIN listings l ON l.id = r.listing_id
                     WHERE l.category_id = c.id AND r.status IN ('ACTIVE', 'RETURNED'))
                  + (SELECT COUNT(*) FROM sales s JOIN listings l ON l.id = s.listing_id
                     WHERE l.category_id = c.id AND s.status = 'COMPLETED') AS deals
                FROM categories c ORDER BY c.sort_order""",
                (rs, i) -> new CategoryCount(rs.getString("name"), rs.getString("color_hex"), rs.getLong("live"), rs.getLong("deals")));
        Map<LocalDate, Long> perDay = new LinkedHashMap<>();
        LocalDate first = LocalDate.now().minusDays(days - 1L);
        for (int i = 0; i < days; i++) {
            perDay.put(first.plusDays(i), 0L);
        }
        jdbc.query("""
                SELECT CAST(created_at AS DATE) AS d, COUNT(*) AS n
                FROM (SELECT created_at FROM rentals UNION ALL SELECT created_at FROM sales) x
                WHERE created_at >= ? GROUP BY CAST(created_at AS DATE)""",
                rs -> {
                    LocalDate day = rs.getObject("d", LocalDate.class);
                    if (perDay.containsKey(day)) {
                        perDay.put(day, rs.getLong("n"));
                    }
                }, first);
        List<DayCount> series = new ArrayList<>();
        perDay.forEach((d, n) -> series.add(new DayCount(d, n)));
        List<TopOwner> top = jdbc.query("""
                SELECT u.id, u.full_name, x.deals, (SELECT ROUND(AVG(rating), 2) FROM reviews WHERE reviewee_id = u.id) AS rating
                FROM (SELECT owner_id, SUM(n) AS deals FROM (
                        SELECT l.owner_id, COUNT(*) AS n FROM rentals r JOIN listings l ON l.id = r.listing_id
                        WHERE r.status IN ('ACTIVE', 'RETURNED') GROUP BY l.owner_id
                        UNION ALL
                        SELECT l.owner_id, COUNT(*) FROM sales s JOIN listings l ON l.id = s.listing_id
                        WHERE s.status = 'COMPLETED' GROUP BY l.owner_id) y GROUP BY owner_id) x
                JOIN users u ON u.id = x.owner_id
                ORDER BY x.deals DESC, rating DESC NULLS LAST LIMIT 5""",
                (rs, i) -> new TopOwner(rs.getLong("id"), rs.getString("full_name"), rs.getLong("deals"),
                        rs.getBigDecimal("rating") == null ? null : rs.getBigDecimal("rating").doubleValue()));

        return jdbc.queryForObject("""
                SELECT
                 (SELECT COUNT(*) FROM users WHERE role = 'STUDENT') AS students,
                 (SELECT COUNT(*) FROM users WHERE role = 'STUDENT' AND verification_status = 'VERIFIED') AS verified,
                 (SELECT COUNT(*) FROM users WHERE status = 'SUSPENDED') AS suspended,
                 (SELECT COUNT(*) FROM users WHERE role = 'STUDENT' AND created_at >= DATE_TRUNC('month', CURRENT_DATE)) AS new_users,
                 (SELECT COUNT(*) FROM listings WHERE status = 'AVAILABLE') AS active_listings,
                 (SELECT COUNT(*) FROM rentals WHERE status = 'ACTIVE') AS active_rentals,
                 (SELECT COUNT(*) FROM rentals WHERE status = 'ACTIVE' AND end_date < CURRENT_DATE) AS overdue,
                 (SELECT COUNT(*) FROM rentals WHERE status = 'AWAITING_PICKUP')
                   + (SELECT COUNT(*) FROM sales WHERE status = 'AWAITING_HANDOFF') AS handoff,
                 (SELECT COUNT(*) FROM offers WHERE status = 'PENDING' AND expires_at > LOCALTIMESTAMP) AS pending_offers,
                 (SELECT COUNT(*) FROM rentals WHERE status = 'RETURNED')
                   + (SELECT COUNT(*) FROM sales WHERE status = 'COMPLETED') AS completed,
                 (SELECT COALESCE(SUM(agreed_price), 0) FROM sales WHERE status = 'COMPLETED') AS sales_value,
                 (SELECT COALESCE(SUM(rental_charge), 0) FROM rentals WHERE kind = 'RENT' AND status IN ('ACTIVE', 'RETURNED')) AS rental_value,
                 (SELECT COALESCE(SUM(security_deposit), 0) FROM rentals WHERE deposit_status = 'HELD') AS deposits_held,
                 (SELECT COALESCE(ROUND(AVG((listed_price - agreed_price) * 100 / listed_price)), 0)
                    FROM sales WHERE status = 'COMPLETED') AS avg_discount,
                 (SELECT COUNT(*) FROM complaints WHERE status IN ('OPEN', 'UNDER_REVIEW', 'AWAITING_INFO')) AS open_complaints,
                 (SELECT COUNT(*) FROM (SELECT user_id FROM risk_flags WHERE status = 'OPEN' GROUP BY user_id
                    HAVING SUM(points) >= 25) x) AS needs_review,
                 (SELECT COALESCE(ROUND(AVG(rating), 2), 0) FROM reviews) AS avg_rating""",
                (rs, i) -> new Overview(rs.getLong("students"), rs.getLong("verified"), rs.getLong("suspended"),
                        rs.getLong("new_users"), rs.getLong("active_listings"), byType, rs.getLong("active_rentals"),
                        rs.getLong("overdue"), rs.getLong("handoff"), rs.getLong("pending_offers"), rs.getLong("completed"),
                        rs.getBigDecimal("sales_value"), rs.getBigDecimal("rental_value"), rs.getBigDecimal("deposits_held"),
                        rs.getInt("avg_discount"), rs.getLong("open_complaints"), rs.getLong("needs_review"),
                        rs.getDouble("avg_rating"), categories, series, top));
    }

    public List<UserRow> users() {
        return jdbc.query("""
                SELECT u.id, u.full_name, u.roll_number, u.email, d.code AS dept, u.year_of_study, u.role, u.status,
                       u.trust_category, u.verification_status, u.demo, u.created_at, u.last_login_at,
                       LEAST(100, (SELECT COALESCE(SUM(f.points), 0) FROM risk_flags f
                                   WHERE f.user_id = u.id AND f.status IN ('OPEN', 'REVIEWED'))) AS risk_score,
                       (SELECT COUNT(*) FROM complaints c WHERE c.reported_user_id = u.id
                          AND c.status IN ('OPEN', 'UNDER_REVIEW', 'AWAITING_INFO')) AS open_complaints,
                       (SELECT COUNT(*) FROM listings l WHERE l.owner_id = u.id AND l.status = 'AVAILABLE') AS live_listings,
                       (SELECT COUNT(*) FROM rentals r JOIN listings l ON l.id = r.listing_id
                          WHERE (r.renter_id = u.id OR l.owner_id = u.id) AND r.status = 'RETURNED')
                       + (SELECT COUNT(*) FROM sales s JOIN listings l ON l.id = s.listing_id
                          WHERE (s.buyer_id = u.id OR l.owner_id = u.id) AND s.status = 'COMPLETED') AS deals,
                       (SELECT ROUND(AVG(rating), 2) FROM reviews WHERE reviewee_id = u.id) AS rating,
                       (SELECT COUNT(*) FROM reviews WHERE reviewee_id = u.id) AS review_count
                FROM users u LEFT JOIN departments d ON d.id = u.department_id
                ORDER BY u.role DESC, u.full_name""",
                (rs, i) -> new UserRow(rs.getLong("id"), rs.getString("full_name"), rs.getString("roll_number"), rs.getString("email"),
                        rs.getString("dept"), (Integer) rs.getObject("year_of_study"), rs.getString("role"), rs.getString("status"),
                        rs.getString("trust_category"), rs.getString("verification_status"), rs.getInt("risk_score"),
                        rs.getLong("open_complaints"), rs.getLong("live_listings"), rs.getLong("deals"),
                        rs.getBigDecimal("rating") == null ? null : rs.getBigDecimal("rating").doubleValue(),
                        rs.getLong("review_count"), rs.getBoolean("demo"),
                        rs.getObject("created_at", java.time.LocalDateTime.class),
                        rs.getObject("last_login_at", java.time.LocalDateTime.class)));
    }
}
