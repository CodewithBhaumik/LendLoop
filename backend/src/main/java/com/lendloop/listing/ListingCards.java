package com.lendloop.listing;

import com.lendloop.common.Refs;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns listing entities into cards. The live numbers (is it out right now, views, saves,
 * open offers, owner rating ...) come from one SQL query for the whole page of results.
 */
@Component
public class ListingCards {

    private static final String STATS_SQL = """
            SELECT l.id,
              (SELECT MAX(r.end_date) FROM rentals r WHERE r.listing_id = l.id
                 AND (r.status = 'ACTIVE' OR (r.status = 'AWAITING_PICKUP' AND r.start_date <= CURRENT_DATE))) AS busy_until,
              (SELECT COUNT(*) FROM rentals r WHERE r.listing_id = l.id AND r.status IN ('ACTIVE', 'RETURNED'))
                + (SELECT COUNT(*) FROM sales s WHERE s.listing_id = l.id AND s.status = 'COMPLETED') AS deals,
              (SELECT COUNT(*) FROM offers o JOIN negotiations n ON n.id = o.negotiation_id
                 WHERE n.listing_id = l.id AND o.status = 'PENDING') AS open_offers,
              (SELECT COUNT(*) FROM listing_views v WHERE v.listing_id = l.id) AS views,
              (SELECT COUNT(*) FROM wishlist_items w WHERE w.listing_id = l.id) AS saves,
              EXISTS (SELECT 1 FROM wishlist_items w2 WHERE w2.listing_id = l.id AND w2.user_id = :viewer) AS saved,
              (SELECT ROUND(AVG(rv.rating), 2) FROM reviews rv WHERE rv.reviewee_id = l.owner_id) AS owner_rating,
              (SELECT COUNT(*) FROM reviews rv WHERE rv.reviewee_id = l.owner_id) AS owner_reviews
            FROM listings l WHERE l.id IN (:ids)
            """;

    private record Stats(LocalDate busyUntil, long deals, long openOffers, long views, long saves, boolean saved,
                         Double ownerRating, long ownerReviews) {
    }

    private final NamedParameterJdbcTemplate jdbc;

    public ListingCards(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Builds cards in the same order as the given listings. Call inside a transaction. */
    public List<ListingDtos.Card> toCards(List<Listing> listings, Long viewerId) {
        if (listings.isEmpty()) {
            return List.of();
        }
        Map<Long, Stats> stats = new HashMap<>();
        jdbc.query(STATS_SQL, Map.of("ids", listings.stream().map(Listing::getId).toList(), "viewer", viewerId), rs -> {
            BigDecimal rating = rs.getBigDecimal("owner_rating");
            stats.put(rs.getLong("id"), new Stats(rs.getObject("busy_until", LocalDate.class), rs.getLong("deals"),
                    rs.getLong("open_offers"), rs.getLong("views"), rs.getLong("saves"), rs.getBoolean("saved"),
                    rating == null ? null : rating.doubleValue(), rs.getLong("owner_reviews")));
        });
        return listings.stream().map(l -> toCard(l, stats.get(l.getId()))).toList();
    }

    public ListingDtos.Card toCard(Listing listing, Long viewerId) {
        return toCards(List.of(listing), viewerId).get(0);
    }

    private static ListingDtos.Card toCard(Listing l, Stats s) {
        var owner = l.getOwner();
        ListingDtos.Owner ownerDto = new ListingDtos.Owner(owner.getId(), owner.getFullName(), Refs.imageUrl(owner.getAvatarPath()),
                owner.isVerified(), owner.getDepartment() == null ? null : owner.getDepartment().getCode(),
                s.ownerRating(), s.ownerReviews());
        String place = l.getPickupLocation() == null ? "On campus" : l.getPickupLocation().getName();
        if (l.getPickupNote() != null && !l.getPickupNote().isBlank()) {
            place += " · " + l.getPickupNote();
        }
        return new ListingDtos.Card(l.getId(), l.getTitle(), l.getType().name(), l.getStatus().name(), l.getHeadlinePrice(),
                l.getSalePrice(), l.getRentDaily(), l.getRentWeekly(), l.getSecurityDeposit(), l.isNegotiable(),
                l.getCondition().name(), Refs.imageUrl(l.getImagePath()), Refs.CategoryRef.of(l.getCategory()), ownerDto, place,
                s.busyUntil(), s.views(), s.saves(), s.deals(), s.openOffers(), s.saved(), l.getCreatedAt(), l.getExpiresAt());
    }
}
