package com.lendloop.user;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/** One SQL statement that collects all the numbers of a student's dashboard and profile. */
@Component
public class UserStatsQuery {

    private static final String SQL = """
            SELECT
             (SELECT COUNT(*) FROM listings WHERE owner_id = :id AND status = 'AVAILABLE') AS active_listings,
             (SELECT COUNT(*) FROM rentals r JOIN listings l ON l.id = r.listing_id WHERE l.owner_id = :id AND r.status = 'RETURNED')
               + (SELECT COUNT(*) FROM sales s JOIN listings l ON l.id = s.listing_id WHERE l.owner_id = :id AND s.status = 'COMPLETED')
               AS deals_owner,
             (SELECT COUNT(*) FROM rentals WHERE renter_id = :id AND status = 'RETURNED')
               + (SELECT COUNT(*) FROM sales WHERE buyer_id = :id AND status = 'COMPLETED') AS deals_customer,
             (SELECT COUNT(*) FROM rentals WHERE renter_id = :id AND status = 'ACTIVE') AS with_me,
             (SELECT COUNT(*) FROM rentals r JOIN listings l ON l.id = r.listing_id WHERE l.owner_id = :id AND r.status = 'ACTIVE')
               AS lent_out,
             (SELECT COUNT(*) FROM rentals WHERE renter_id = :id AND status = 'ACTIVE' AND end_date < CURRENT_DATE) AS overdue,
             (SELECT COUNT(*) FROM offers o JOIN negotiations n ON n.id = o.negotiation_id JOIN listings l ON l.id = n.listing_id
               WHERE o.status = 'PENDING' AND o.expires_at > LOCALTIMESTAMP AND o.made_by <> :id
               AND (n.buyer_id = :id OR l.owner_id = :id)) AS to_answer,
             (SELECT COUNT(*) FROM offers WHERE status = 'PENDING' AND expires_at > LOCALTIMESTAMP AND made_by = :id) AS waiting,
             (SELECT COUNT(*) FROM rentals r JOIN listings l ON l.id = r.listing_id
               WHERE r.status = 'AWAITING_PICKUP' AND (r.renter_id = :id OR l.owner_id = :id))
               + (SELECT COUNT(*) FROM sales s JOIN listings l ON l.id = s.listing_id
               WHERE s.status = 'AWAITING_HANDOFF' AND (s.buyer_id = :id OR l.owner_id = :id)) AS handoff,
             (SELECT COUNT(*) FROM rentals r JOIN listings l ON l.id = r.listing_id
               WHERE l.owner_id = :id AND r.status = 'RETURNED' AND r.deposit_status = 'HELD') AS to_settle,
             (SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payer_id = :id AND status = 'PENDING') AS due,
             (SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payee_id = :id AND status = 'PAID'
               AND purpose IN ('SALE_PRICE', 'RENTAL_FEE', 'LATE_FEE', 'DAMAGE_CHARGE')) AS earned,
             (SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payer_id = :id AND status = 'PAID'
               AND purpose IN ('SALE_PRICE', 'RENTAL_FEE', 'LATE_FEE', 'DAMAGE_CHARGE')) AS spent,
             (SELECT COUNT(*) FROM wishlist_items WHERE user_id = :id) AS saved,
             (SELECT COUNT(*) FROM messages m JOIN negotiations n ON n.id = m.negotiation_id JOIN listings l ON l.id = n.listing_id
               WHERE m.sender_id <> :id AND m.read_at IS NULL AND (n.buyer_id = :id OR l.owner_id = :id)) AS unread,
             (SELECT COALESCE(ROUND(AVG(rating), 2), 0) FROM reviews WHERE reviewee_id = :id) AS avg_rating,
             (SELECT COUNT(*) FROM reviews WHERE reviewee_id = :id) AS review_count,
             (SELECT COALESCE(ROUND(AVG(rating), 2), 0) FROM reviews WHERE reviewee_id = :id
               AND reviewee_role IN ('LENDER', 'SELLER')) AS owner_rating,
             (SELECT COALESCE(ROUND(AVG(rating), 2), 0) FROM reviews WHERE reviewee_id = :id
               AND reviewee_role IN ('BORROWER', 'BUYER')) AS customer_rating,
             (SELECT COUNT(*) FROM rentals WHERE renter_id = :id AND status = 'RETURNED') AS returns_done,
             (SELECT COUNT(*) FROM rentals WHERE renter_id = :id AND status = 'RETURNED'
               AND CAST(returned_at AS DATE) <= end_date) AS returns_on_time
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public UserStatsQuery(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UserDtos.Stats forUser(Long userId) {
        return jdbc.queryForObject(SQL, Map.of("id", userId), (rs, i) -> new UserDtos.Stats(
                rs.getLong("active_listings"), rs.getLong("deals_owner"), rs.getLong("deals_customer"), rs.getLong("with_me"),
                rs.getLong("lent_out"), rs.getLong("overdue"), rs.getLong("to_answer"), rs.getLong("waiting"),
                rs.getLong("handoff"), rs.getLong("to_settle"), rs.getBigDecimal("due"), rs.getBigDecimal("earned"),
                rs.getBigDecimal("spent"), rs.getLong("saved"), rs.getLong("unread"), rs.getDouble("avg_rating"),
                rs.getLong("review_count"), rs.getDouble("owner_rating"), rs.getDouble("customer_rating"),
                rs.getLong("returns_done"), rs.getLong("returns_on_time")));
    }
}
