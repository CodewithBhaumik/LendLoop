package com.lendloop.dao;

import com.lendloop.model.ListingType;
import com.lendloop.model.PlatformStats;
import com.lendloop.model.UserStats;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Aggregate numbers for dashboards (read-only). */
public class StatsDao extends BaseDao {

    /** Personal dashboard / profile numbers. */
    public UserStats userStats(int userId) {
        // every placeholder in this statement is the same user id
        String sql = "SELECT "
                        + "(SELECT COUNT(*) FROM items WHERE owner_id = ? AND status = 'AVAILABLE') AS active_listings, "
                        + "(SELECT COUNT(*) FROM rental_transactions t JOIN items i ON i.item_id = t.item_id "
                        + "   WHERE i.owner_id = ? AND t.status = 'RETURNED') "
                        + " + (SELECT COUNT(*) FROM sale_transactions s JOIN items i ON i.item_id = s.item_id "
                        + "   WHERE i.owner_id = ? AND s.status = 'COMPLETED') AS deals_owner, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE renter_id = ? AND status = 'RETURNED') "
                        + " + (SELECT COUNT(*) FROM sale_transactions WHERE buyer_id = ? AND status = 'COMPLETED') AS deals_customer, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE renter_id = ? AND status = 'ACTIVE') AS with_me, "
                        + "(SELECT COUNT(*) FROM rental_transactions t JOIN items i ON i.item_id = t.item_id "
                        + "   WHERE i.owner_id = ? AND t.status = 'ACTIVE') AS lent_out, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE renter_id = ? AND status = 'ACTIVE' AND end_date < CURDATE()) AS overdue, "
                        + "(SELECT COUNT(*) FROM offers o JOIN negotiations n ON n.negotiation_id = o.negotiation_id "
                        + "   JOIN items i ON i.item_id = n.item_id WHERE o.status = 'PENDING' AND o.expires_at > NOW() "
                        + "   AND o.made_by <> ? AND (n.buyer_id = ? OR i.owner_id = ?)) AS to_answer, "
                        + "(SELECT COUNT(*) FROM offers o WHERE o.status = 'PENDING' AND o.expires_at > NOW() AND o.made_by = ?) AS waiting, "
                        + "(SELECT COUNT(*) FROM rental_transactions t JOIN items i ON i.item_id = t.item_id "
                        + "   WHERE t.status = 'AWAITING_PICKUP' AND (t.renter_id = ? OR i.owner_id = ?)) "
                        + " + (SELECT COUNT(*) FROM sale_transactions s JOIN items i ON i.item_id = s.item_id "
                        + "   WHERE s.status = 'AWAITING_HANDOFF' AND (s.buyer_id = ? OR i.owner_id = ?)) AS handoff, "
                        + "(SELECT COUNT(*) FROM rental_transactions t JOIN items i ON i.item_id = t.item_id "
                        + "   WHERE i.owner_id = ? AND t.status = 'RETURNED' AND t.deposit_status = 'HELD') AS to_settle, "
                        + "(SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payer_id = ? AND status = 'PENDING') AS due, "
                        + "(SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payee_id = ? AND status = 'PAID' "
                        + "   AND purpose IN ('SALE_PRICE','RENTAL_FEE','LATE_FEE','DAMAGE_CHARGE')) AS earned, "
                        + "(SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payer_id = ? AND status = 'PAID' "
                        + "   AND purpose IN ('SALE_PRICE','RENTAL_FEE','LATE_FEE','DAMAGE_CHARGE')) AS spent, "
                        + "(SELECT COUNT(*) FROM wishlists WHERE user_id = ?) AS saved, "
                        + "(SELECT COUNT(*) FROM messages m JOIN negotiations n ON n.negotiation_id = m.negotiation_id "
                        + "   JOIN items i ON i.item_id = n.item_id WHERE m.sender_id <> ? AND m.read_at IS NULL "
                        + "   AND (n.buyer_id = ? OR i.owner_id = ?)) AS unread, "
                        + "COALESCE(rep.avg_rating, 0) AS avg_rating, COALESCE(rep.review_count, 0) AS review_count, "
                        + "COALESCE(rep.owner_rating, 0) AS owner_rating, COALESCE(rep.customer_rating, 0) AS customer_rating, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE renter_id = ? AND status = 'RETURNED') AS returns_done, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE renter_id = ? AND status = 'RETURNED' "
                        + "   AND DATE(returned_at) <= end_date) AS returns_on_time "
                        + "FROM v_user_reputation rep WHERE rep.user_id = ?";
        Object[] params = new Object[(int) sql.chars().filter(ch -> ch == '?').count()];
        java.util.Arrays.fill(params, userId);
        return queryOne(sql,
                rs -> new UserStats(rs.getInt("active_listings"), rs.getInt("deals_owner"), rs.getInt("deals_customer"),
                        rs.getInt("with_me"), rs.getInt("lent_out"), rs.getInt("overdue"), rs.getInt("to_answer"),
                        rs.getInt("waiting"), rs.getInt("handoff"), rs.getInt("to_settle"), money(rs, "due"),
                        money(rs, "earned"), money(rs, "spent"), rs.getInt("saved"), rs.getInt("unread"),
                        rs.getDouble("avg_rating"), rs.getInt("review_count"), rs.getDouble("owner_rating"),
                        rs.getDouble("customer_rating"), rs.getInt("returns_done"), rs.getInt("returns_on_time")),
                params).orElseThrow();
    }

    /** Marketplace-wide numbers for the admin overview, with a per-day series of {@code days} days. */
    public PlatformStats platformStats(int days) {
        Map<ListingType, Integer> byType = new EnumMap<>(ListingType.class);
        for (ListingType t : ListingType.values()) {
            byType.put(t, 0);
        }
        query("SELECT listing_type, COUNT(*) AS n FROM items WHERE status = 'AVAILABLE' GROUP BY listing_type", rs -> {
            byType.put(enumOf(ListingType.class, rs.getString("listing_type")), rs.getInt("n"));
            return null;
        });

        Map<String, Integer> itemsByCategory = new LinkedHashMap<>();
        Map<String, Integer> dealsByCategory = new LinkedHashMap<>();
        Map<String, String> colors = new LinkedHashMap<>();
        query("SELECT c.name, c.color_hex, "
                + "(SELECT COUNT(*) FROM items i WHERE i.category_id = c.category_id AND i.status = 'AVAILABLE') AS items, "
                + "(SELECT COUNT(*) FROM rental_transactions t JOIN items i ON i.item_id = t.item_id "
                + "   WHERE i.category_id = c.category_id AND t.status IN ('ACTIVE','RETURNED')) "
                + " + (SELECT COUNT(*) FROM sale_transactions s JOIN items i ON i.item_id = s.item_id "
                + "   WHERE i.category_id = c.category_id AND s.status = 'COMPLETED') AS deals "
                + "FROM categories c ORDER BY c.sort_order, c.name", rs -> {
                    itemsByCategory.put(rs.getString("name"), rs.getInt("items"));
                    dealsByCategory.put(rs.getString("name"), rs.getInt("deals"));
                    colors.put(rs.getString("name"), rs.getString("color_hex"));
                    return null;
                });

        Map<LocalDate, Integer> counts = new LinkedHashMap<>();
        LocalDate first = LocalDate.now().minusDays(days - 1L);
        for (int i = 0; i < days; i++) {
            counts.put(first.plusDays(i), 0);
        }
        query("SELECT DATE(created_at) AS d, COUNT(*) AS n FROM ("
                + " SELECT created_at FROM rental_transactions UNION ALL SELECT created_at FROM sale_transactions) x "
                + "WHERE created_at >= ? GROUP BY DATE(created_at)", rs -> {
                    LocalDate d = date(rs, "d");
                    if (counts.containsKey(d)) {
                        counts.put(d, rs.getInt("n"));
                    }
                    return null;
                }, first);
        List<PlatformStats.DailyCount> perDay = new ArrayList<>();
        counts.forEach((d, n) -> perDay.add(new PlatformStats.DailyCount(d, n)));

        return queryOne("SELECT "
                        + "(SELECT COUNT(*) FROM users WHERE role = 'STUDENT') AS students, "
                        + "(SELECT COUNT(*) FROM users u JOIN student_verification v ON v.user_id = u.user_id "
                        + "   WHERE u.role = 'STUDENT' AND v.status = 'VERIFIED') AS verified, "
                        + "(SELECT COUNT(*) FROM users WHERE status = 'SUSPENDED') AS suspended, "
                        + "(SELECT COUNT(*) FROM users WHERE role = 'STUDENT' AND created_at >= DATE_FORMAT(CURDATE(), '%Y-%m-01')) AS new_users, "
                        + "(SELECT COUNT(*) FROM items WHERE status = 'AVAILABLE') AS active_listings, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE status = 'ACTIVE') AS active_rentals, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE status = 'ACTIVE' AND end_date < CURDATE()) AS overdue, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE status = 'AWAITING_PICKUP') "
                        + " + (SELECT COUNT(*) FROM sale_transactions WHERE status = 'AWAITING_HANDOFF') AS handoff, "
                        + "(SELECT COUNT(*) FROM offers WHERE status = 'PENDING' AND expires_at > NOW()) AS pending_offers, "
                        + "(SELECT COUNT(*) FROM rental_transactions WHERE status = 'RETURNED') "
                        + " + (SELECT COUNT(*) FROM sale_transactions WHERE status = 'COMPLETED') AS completed, "
                        + "(SELECT COALESCE(SUM(agreed_price), 0) FROM sale_transactions WHERE status = 'COMPLETED') AS sales_value, "
                        + "(SELECT COALESCE(SUM(rental_charge), 0) FROM rental_transactions WHERE kind = 'RENT' "
                        + "   AND status IN ('ACTIVE','RETURNED')) AS rental_value, "
                        + "(SELECT COALESCE(SUM(security_deposit), 0) FROM rental_transactions WHERE deposit_status = 'HELD') AS deposits_held, "
                        + "(SELECT COALESCE(ROUND(AVG((listed_price - agreed_price) * 100 / listed_price)), 0) "
                        + "   FROM sale_transactions WHERE status = 'COMPLETED') AS avg_discount, "
                        + "(SELECT COUNT(*) FROM complaints WHERE status IN ('OPEN','UNDER_REVIEW','AWAITING_INFO')) AS open_complaints, "
                        + "(SELECT COUNT(*) FROM (SELECT user_id FROM risk_flags WHERE status = 'OPEN' GROUP BY user_id "
                        + "   HAVING SUM(points) >= 25) x) AS needs_review, "
                        + "(SELECT COALESCE(ROUND(AVG(rating), 2), 0) FROM reviews) AS avg_rating",
                rs -> new PlatformStats(rs.getInt("students"), rs.getInt("verified"), rs.getInt("suspended"),
                        rs.getInt("new_users"), rs.getInt("active_listings"), byType, rs.getInt("active_rentals"),
                        rs.getInt("overdue"), rs.getInt("handoff"), rs.getInt("pending_offers"), rs.getInt("completed"),
                        money(rs, "sales_value"), money(rs, "rental_value"), money(rs, "deposits_held"),
                        rs.getInt("avg_discount"), rs.getInt("open_complaints"), rs.getInt("needs_review"),
                        rs.getDouble("avg_rating"), itemsByCategory, dealsByCategory, colors, perDay))
                .orElseThrow();
    }

    /** Numbers for the sign-in screen: live listings, students and average rating. */
    public int[] communityNumbers() {
        return queryOne("SELECT (SELECT COUNT(*) FROM items WHERE status = 'AVAILABLE') AS items, "
                        + "(SELECT COUNT(*) FROM users WHERE role = 'STUDENT' AND status = 'ACTIVE') AS students, "
                        + "(SELECT COALESCE(ROUND(AVG(rating) * 10), 0) FROM reviews) AS rating10",
                rs -> new int[]{rs.getInt("items"), rs.getInt("students"), rs.getInt("rating10")}).orElse(new int[3]);
    }

    /** Total money that changed hands (simulated): completed sales plus paid rental fees. */
    public BigDecimal totalVolume() {
        return queryOne("SELECT COALESCE(SUM(amount), 0) AS v FROM payments WHERE status = 'PAID' "
                + "AND purpose IN ('SALE_PRICE','RENTAL_FEE')", rs -> money(rs, "v")).orElse(BigDecimal.ZERO);
    }
}
