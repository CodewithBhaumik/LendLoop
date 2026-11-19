package com.lendloop.dao;

import com.lendloop.model.Item;
import com.lendloop.model.ItemCondition;
import com.lendloop.model.ItemFilter;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access for the {@code items} table (listings). */
public class ItemDao extends BaseDao {

    /** The price shown on cards: sale price, daily rent or 0 for free listings. */
    static final String HEADLINE_PRICE =
            "(CASE i.listing_type WHEN 'SALE' THEN i.sale_price WHEN 'RENT' THEN i.rent_daily ELSE 0 END)";

    /**
     * Base query: the listing plus category, owner, reputation, pickup place and live numbers.
     * {@code busy_until} is the due date of a booking currently holding the item (NULL = free
     * now). The single {@code ?} is the viewer's user id (for the "saved" heart).
     */
    private static final String SELECT =
            "SELECT i.*, c.name AS category_name, c.icon_key, c.color_hex, "
                    + "u.full_name AS owner_name, u.avatar_path AS owner_avatar, d.code AS owner_dept, "
                    + "(COALESCE(sv.status, 'PENDING') = 'VERIFIED') AS owner_verified, "
                    + "COALESCE(rep.avg_rating, 0) AS owner_rating, COALESCE(rep.review_count, 0) AS owner_reviews, "
                    + "loc.name AS pickup_location_name, "
                    + "(SELECT MAX(t.end_date) FROM rental_transactions t WHERE t.item_id = i.item_id AND (t.status = 'ACTIVE' "
                    + "   OR (t.status = 'AWAITING_PICKUP' AND t.start_date <= CURDATE()))) AS busy_until, "
                    + "(SELECT COUNT(*) FROM rental_transactions t WHERE t.item_id = i.item_id AND t.status IN ('ACTIVE','RETURNED')) "
                    + " + (SELECT COUNT(*) FROM sale_transactions s WHERE s.item_id = i.item_id AND s.status = 'COMPLETED') AS times_dealt, "
                    + "(SELECT COUNT(*) FROM offers o JOIN negotiations n ON n.negotiation_id = o.negotiation_id "
                    + "   WHERE n.item_id = i.item_id AND o.status = 'PENDING') AS open_offers, "
                    + "(SELECT COUNT(*) FROM item_views iv WHERE iv.item_id = i.item_id) AS view_count, "
                    + "(SELECT COUNT(*) FROM wishlists w WHERE w.item_id = i.item_id) AS save_count, "
                    + "EXISTS (SELECT 1 FROM wishlists w2 WHERE w2.item_id = i.item_id AND w2.user_id = ?) AS saved_by_me "
                    + "FROM items i "
                    + "JOIN categories c ON c.category_id = i.category_id "
                    + "JOIN users u ON u.user_id = i.owner_id "
                    + "LEFT JOIN departments d ON d.department_id = u.department_id "
                    + "LEFT JOIN student_verification sv ON sv.user_id = u.user_id "
                    + "LEFT JOIN v_user_reputation rep ON rep.user_id = u.user_id "
                    + "LEFT JOIN campus_locations loc ON loc.location_id = i.pickup_location_id ";

    /** Listings anyone can browse: live, not expired, owner not suspended. */
    private static final String PUBLIC_WHERE =
            "WHERE i.status = 'AVAILABLE' AND u.status = 'ACTIVE' AND (i.expires_at IS NULL OR i.expires_at > NOW()) ";

    private static Item map(ResultSet rs) throws SQLException {
        Item item = mapBasic(rs);
        item.setCategoryName(rs.getString("category_name"));
        item.setCategoryIcon(rs.getString("icon_key"));
        item.setCategoryColor(rs.getString("color_hex"));
        item.setOwnerName(rs.getString("owner_name"));
        item.setOwnerAvatar(rs.getString("owner_avatar"));
        item.setOwnerDepartment(rs.getString("owner_dept"));
        item.setOwnerVerified(rs.getBoolean("owner_verified"));
        item.setOwnerRating(rs.getDouble("owner_rating"));
        item.setOwnerReviewCount(rs.getInt("owner_reviews"));
        item.setPickupLocationName(rs.getString("pickup_location_name"));
        item.setBusyUntil(date(rs, "busy_until"));
        item.setTimesDealt(rs.getInt("times_dealt"));
        item.setOpenOffers(rs.getInt("open_offers"));
        item.setViewCount(rs.getInt("view_count"));
        item.setSaveCount(rs.getInt("save_count"));
        item.setSavedByMe(rs.getBoolean("saved_by_me"));
        return item;
    }

    private static Item mapBasic(ResultSet rs) throws SQLException {
        Item item = new Item();
        item.setId(rs.getInt("item_id"));
        item.setOwnerId(rs.getInt("owner_id"));
        item.setCategoryId(rs.getInt("category_id"));
        item.setTitle(rs.getString("title"));
        item.setDescription(rs.getString("description"));
        item.setCondition(enumOf(ItemCondition.class, rs.getString("item_condition")));
        item.setListingType(enumOf(ListingType.class, rs.getString("listing_type")));
        item.setSalePrice(nullableMoney(rs, "sale_price"));
        item.setRentDaily(nullableMoney(rs, "rent_daily"));
        item.setRentWeekly(nullableMoney(rs, "rent_weekly"));
        item.setSecurityDeposit(money(rs, "security_deposit"));
        item.setLateFeeDaily(money(rs, "late_fee_daily"));
        item.setMinDays(rs.getInt("min_days"));
        item.setMaxDays(rs.getInt("max_days"));
        item.setNegotiable(rs.getBoolean("negotiable"));
        item.setPickupLocationId(nullableInt(rs, "pickup_location_id"));
        item.setPickupNote(rs.getString("pickup_note"));
        item.setBorrowingTerms(rs.getString("borrowing_terms"));
        item.setImagePath(rs.getString("image_path"));
        item.setStatus(enumOf(ItemStatus.class, rs.getString("status")));
        item.setRemovedReason(rs.getString("removed_reason"));
        item.setExpiresAt(dateTime(rs, "expires_at"));
        item.setCreatedAt(dateTime(rs, "created_at"));
        item.setUpdatedAt(dateTime(rs, "updated_at"));
        return item;
    }

    /** Explore screen search. */
    public List<Item> search(ItemFilter filter, int viewerId) {
        StringBuilder sql = new StringBuilder(SELECT).append(PUBLIC_WHERE);
        List<Object> params = new ArrayList<>();
        params.add(viewerId);
        if (filter.getQuery() != null && !filter.getQuery().isBlank()) {
            sql.append("AND (i.title LIKE ? OR i.description LIKE ? OR c.name LIKE ?) ");
            String pattern = likePattern(filter.getQuery());
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (filter.getCategoryId() != null) {
            sql.append("AND i.category_id = ? ");
            params.add(filter.getCategoryId());
        }
        if (filter.getListingType() != null) {
            sql.append("AND i.listing_type = ? ");
            params.add(filter.getListingType());
        }
        if (filter.getCondition() != null) {
            sql.append("AND i.item_condition = ? ");
            params.add(filter.getCondition());
        }
        if (filter.getLocationId() != null) {
            sql.append("AND i.pickup_location_id = ? ");
            params.add(filter.getLocationId());
        }
        if (filter.getMaxPrice() != null) {
            sql.append("AND ").append(HEADLINE_PRICE).append(" <= ? ");
            params.add(filter.getMaxPrice());
        }
        if (filter.isVerifiedOwnersOnly()) {
            sql.append("AND sv.status = 'VERIFIED' ");
        }
        if (filter.isNegotiableOnly()) {
            sql.append("AND i.negotiable = TRUE AND i.listing_type <> 'FREE' ");
        }
        if (filter.getExcludeOwnerId() != null) {
            sql.append("AND i.owner_id <> ? ");
            params.add(filter.getExcludeOwnerId());
        }
        if (filter.isAvailableNowOnly()) {
            // MySQL allows HAVING on a select-list alias without GROUP BY
            sql.append("HAVING busy_until IS NULL ");
        }
        switch (filter.getSort()) {
            case PRICE_LOW:
                sql.append("ORDER BY ").append(HEADLINE_PRICE).append(" ASC, i.created_at DESC ");
                break;
            case PRICE_HIGH:
                sql.append("ORDER BY ").append(HEADLINE_PRICE).append(" DESC, i.created_at DESC ");
                break;
            case POPULAR:
                sql.append("ORDER BY (view_count + 3 * save_count + 5 * times_dealt) DESC, i.created_at DESC ");
                break;
            case TOP_RATED:
                sql.append("ORDER BY owner_rating DESC, owner_reviews DESC, i.created_at DESC ");
                break;
            default:
                sql.append("ORDER BY i.created_at DESC ");
        }
        sql.append("LIMIT ?");
        params.add(filter.getLimit());
        return query(sql.toString(), ItemDao::map, params.toArray());
    }

    public Optional<Item> findById(int itemId, int viewerId) {
        return queryOne(SELECT + "WHERE i.item_id = ?", ItemDao::map, viewerId, itemId);
    }

    public Optional<Item> findById(Connection connection, int itemId) throws SQLException {
        return queryOne(connection, SELECT + "WHERE i.item_id = ?", ItemDao::map, 0, itemId);
    }

    /** The owner's listings, including ones an admin removed (so they can see why). */
    public List<Item> findByOwner(int ownerId, int viewerId) {
        return query(SELECT + "WHERE i.owner_id = ? AND i.status <> 'DELETED' "
                        + "ORDER BY FIELD(i.status, 'AVAILABLE','RESERVED','PAUSED','EXPIRED','SOLD','REMOVED'), i.created_at DESC",
                ItemDao::map, viewerId, ownerId);
    }

    /** Another student's live listings, for their public profile. */
    public List<Item> findPublicByOwner(int ownerId, int viewerId) {
        return query(SELECT + PUBLIC_WHERE + "AND i.owner_id = ? ORDER BY i.created_at DESC", ItemDao::map, viewerId, ownerId);
    }

    public List<Item> findSaved(int userId) {
        return query(SELECT + "JOIN wishlists ws ON ws.item_id = i.item_id AND ws.user_id = ? "
                        + "WHERE i.status <> 'DELETED' ORDER BY ws.created_at DESC",
                ItemDao::map, userId, userId);
    }

    public List<Item> findRecentlyViewed(int userId, int limit) {
        return query(SELECT + "JOIN (SELECT item_id, MAX(viewed_at) AS last_view FROM item_views WHERE user_id = ? "
                        + "GROUP BY item_id) rv ON rv.item_id = i.item_id "
                        + PUBLIC_WHERE + "AND i.owner_id <> ? ORDER BY rv.last_view DESC LIMIT ?",
                ItemDao::map, userId, userId, userId, limit);
    }

    /** Most viewed, saved and negotiated listings of the last week. */
    public List<Item> findTrending(int viewerId, int limit) {
        return query(SELECT + "LEFT JOIN (SELECT item_id, COUNT(*) AS n FROM item_views "
                        + "WHERE viewed_at > NOW() - INTERVAL 7 DAY GROUP BY item_id) tv ON tv.item_id = i.item_id "
                        + "LEFT JOIN (SELECT item_id, COUNT(*) AS n FROM wishlists "
                        + "WHERE created_at > NOW() - INTERVAL 14 DAY GROUP BY item_id) tw ON tw.item_id = i.item_id "
                        + "LEFT JOIN (SELECT item_id, COUNT(*) AS n FROM negotiations "
                        + "WHERE created_at > NOW() - INTERVAL 7 DAY GROUP BY item_id) tn ON tn.item_id = i.item_id "
                        + PUBLIC_WHERE + "AND i.owner_id <> ? "
                        + "AND (COALESCE(tv.n, 0) + COALESCE(tw.n, 0) + COALESCE(tn.n, 0)) > 0 "
                        + "ORDER BY (COALESCE(tv.n, 0) + 3 * COALESCE(tw.n, 0) + 5 * COALESCE(tn.n, 0)) DESC, i.created_at DESC "
                        + "LIMIT ?",
                ItemDao::map, viewerId, viewerId, limit);
    }

    /**
     * "Picked for you": categories the student viewed, saved or negotiated in get the highest
     * weight; listings from the same department and better-rated owners come next. Listings
     * the student already talks about are skipped.
     */
    public List<Item> findRecommended(int userId, Integer departmentId, int limit) {
        return query(SELECT + "LEFT JOIN (SELECT i2.category_id, SUM(x.w) AS w FROM ("
                        + "   SELECT item_id, 1 AS w FROM item_views WHERE user_id = ? AND viewed_at > NOW() - INTERVAL 30 DAY "
                        + "   UNION ALL SELECT item_id, 3 FROM wishlists WHERE user_id = ? "
                        + "   UNION ALL SELECT item_id, 4 FROM negotiations WHERE buyer_id = ?) x "
                        + "   JOIN items i2 ON i2.item_id = x.item_id GROUP BY i2.category_id) pref ON pref.category_id = i.category_id "
                        + PUBLIC_WHERE + "AND i.owner_id <> ? "
                        + "AND NOT EXISTS (SELECT 1 FROM negotiations n2 WHERE n2.item_id = i.item_id AND n2.buyer_id = ?) "
                        + "ORDER BY COALESCE(pref.w, 0) DESC, (u.department_id <=> ?) DESC, owner_rating DESC, i.created_at DESC "
                        + "LIMIT ?",
                ItemDao::map, userId, userId, userId, userId, userId, userId, departmentId, limit);
    }

    /** Admin listing monitor: every listing, optionally filtered. */
    public List<Item> findAllForAdmin(String text, ItemStatus status, ListingType type) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        params.add(0);
        if (text != null && !text.isBlank()) {
            sql.append("AND (i.title LIKE ? OR u.full_name LIKE ? OR u.roll_number LIKE ?) ");
            String pattern = likePattern(text);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (status != null) {
            sql.append("AND i.status = ? ");
            params.add(status);
        }
        if (type != null) {
            sql.append("AND i.listing_type = ? ");
            params.add(type);
        }
        sql.append("ORDER BY i.created_at DESC");
        return query(sql.toString(), ItemDao::map, params.toArray());
    }

    /**
     * Locks the listing row until the surrounding transaction ends. Two people accepting,
     * buying or booking the same item at the same moment are processed one after the other.
     */
    public Optional<Item> lockForUpdate(Connection connection, int itemId) throws SQLException {
        return queryOne(connection, "SELECT * FROM items WHERE item_id = ? FOR UPDATE", ItemDao::mapBasic, itemId);
    }

    public int insert(Item item) {
        return insert("INSERT INTO items (owner_id, category_id, title, description, item_condition, listing_type, sale_price, "
                        + "rent_daily, rent_weekly, security_deposit, late_fee_daily, min_days, max_days, negotiable, "
                        + "pickup_location_id, pickup_note, borrowing_terms, image_path, status, expires_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                item.getOwnerId(), item.getCategoryId(), item.getTitle(), item.getDescription(), item.getCondition(),
                item.getListingType(), item.getSalePrice(), item.getRentDaily(), item.getRentWeekly(),
                item.getSecurityDeposit(), item.getLateFeeDaily(), item.getMinDays(), item.getMaxDays(), item.isNegotiable(),
                item.getPickupLocationId(), item.getPickupNote(), item.getBorrowingTerms(), item.getImagePath(),
                item.getStatus(), item.getExpiresAt());
    }

    /** Updates the editable fields. The owner check is part of the WHERE clause. */
    public int update(Connection connection, Item item) throws SQLException {
        return update(connection, "UPDATE items SET category_id = ?, title = ?, description = ?, item_condition = ?, listing_type = ?, "
                        + "sale_price = ?, rent_daily = ?, rent_weekly = ?, security_deposit = ?, late_fee_daily = ?, min_days = ?, "
                        + "max_days = ?, negotiable = ?, pickup_location_id = ?, pickup_note = ?, borrowing_terms = ?, image_path = ? "
                        + "WHERE item_id = ? AND owner_id = ?",
                item.getCategoryId(), item.getTitle(), item.getDescription(), item.getCondition(), item.getListingType(),
                item.getSalePrice(), item.getRentDaily(), item.getRentWeekly(), item.getSecurityDeposit(),
                item.getLateFeeDaily(), item.getMinDays(), item.getMaxDays(), item.isNegotiable(),
                item.getPickupLocationId(), item.getPickupNote(), item.getBorrowingTerms(), item.getImagePath(),
                item.getId(), item.getOwnerId());
    }

    public void updateStatus(Connection connection, int itemId, ItemStatus status, String reason) throws SQLException {
        update(connection, "UPDATE items SET status = ?, removed_reason = ? WHERE item_id = ?", status, reason, itemId);
    }

    public void updateStatus(int itemId, ItemStatus status, String reason) {
        update("UPDATE items SET status = ?, removed_reason = ? WHERE item_id = ?", status, reason, itemId);
    }

    public void renew(Connection connection, int itemId, LocalDateTime expiresAt) throws SQLException {
        update(connection, "UPDATE items SET status = 'AVAILABLE', removed_reason = NULL, expires_at = ? WHERE item_id = ?",
                expiresAt, itemId);
    }

    /** Live listings whose lifetime ended; locked so the expiry job can update them safely. */
    public List<Item> lockExpired(Connection connection) throws SQLException {
        return query(connection, "SELECT * FROM items WHERE status IN ('AVAILABLE','PAUSED') AND expires_at IS NOT NULL "
                + "AND expires_at <= NOW() FOR UPDATE", ItemDao::mapBasic);
    }

    /** Title and headline price of a listing, for price comparisons. */
    public record PricePoint(String title, BigDecimal price) {
    }

    /**
     * Listings of the same category and type that are live or were sold in the last 180 days,
     * used for the price insight (the service keeps only those with a similar title).
     */
    public List<PricePoint> comparablePrices(int categoryId, ListingType type, int excludeItemId) {
        return query("SELECT i.title, " + HEADLINE_PRICE + " AS price FROM items i WHERE i.category_id = ? AND i.listing_type = ? "
                        + "AND i.item_id <> ? AND (i.status IN ('AVAILABLE','RESERVED') "
                        + "OR (i.status = 'SOLD' AND i.updated_at > NOW() - INTERVAL 180 DAY)) ORDER BY price",
                rs -> new PricePoint(rs.getString("title"), rs.getBigDecimal("price")), categoryId, type, excludeItemId);
    }

    /** Lowest live sale price of a similar item in the same category (for the rent-vs-buy hint). */
    public Optional<Item> findCheapestForSale(int categoryId, String titleWord, int excludeOwnerId) {
        return queryOne(SELECT + PUBLIC_WHERE + "AND i.listing_type = 'SALE' AND i.category_id = ? AND i.title LIKE ? "
                        + "AND i.owner_id <> ? ORDER BY i.sale_price ASC LIMIT 1",
                ItemDao::map, 0, categoryId, likePattern(titleWord), excludeOwnerId);
    }

    public int countLiveByOwner(int ownerId) {
        return queryInt("SELECT COUNT(*) FROM items WHERE owner_id = ? AND status IN ('AVAILABLE','PAUSED','RESERVED')", ownerId);
    }
}
