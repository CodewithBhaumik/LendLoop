package com.lendloop.dao;

import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;
import com.lendloop.model.Negotiation;
import com.lendloop.model.NegotiationStatus;
import com.lendloop.model.Offer;
import com.lendloop.model.OfferStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Data access for {@code negotiations}: one conversation per interested student and listing. */
public class NegotiationDao extends BaseDao {

    /** The single {@code ?} is the viewer's user id, used for the unread counter. */
    private static final String SELECT =
            "SELECT n.*, i.title AS item_title, i.image_path, i.listing_type, i.status AS item_status, i.owner_id, "
                    + ItemDao.HEADLINE_PRICE + " AS list_price, c.color_hex, c.icon_key, "
                    + "o.full_name AS owner_name, o.avatar_path AS owner_avatar, "
                    + "b.full_name AS buyer_name, b.avatar_path AS buyer_avatar, "
                    + "(SELECT m.body FROM messages m WHERE m.negotiation_id = n.negotiation_id "
                    + "   ORDER BY m.created_at DESC, m.message_id DESC LIMIT 1) AS last_message, "
                    + "(SELECT COUNT(*) FROM messages m2 WHERE m2.negotiation_id = n.negotiation_id AND m2.sender_id <> ? "
                    + "   AND m2.read_at IS NULL) AS unread, "
                    + "po.offer_id AS p_offer_id, po.made_by AS p_made_by, po.amount AS p_amount, po.start_date AS p_start, "
                    + "po.end_date AS p_end, po.expires_at AS p_expires, po.created_at AS p_created "
                    + "FROM negotiations n "
                    + "JOIN items i ON i.item_id = n.item_id "
                    + "JOIN categories c ON c.category_id = i.category_id "
                    + "JOIN users o ON o.user_id = i.owner_id "
                    + "JOIN users b ON b.user_id = n.buyer_id "
                    + "LEFT JOIN offers po ON po.offer_id = (SELECT MAX(o2.offer_id) FROM offers o2 "
                    + "   WHERE o2.negotiation_id = n.negotiation_id AND o2.status = 'PENDING') ";

    private static Negotiation mapBasic(ResultSet rs) throws SQLException {
        Negotiation n = new Negotiation();
        n.setId(rs.getInt("negotiation_id"));
        n.setItemId(rs.getInt("item_id"));
        n.setBuyerId(rs.getInt("buyer_id"));
        n.setStatus(enumOf(NegotiationStatus.class, rs.getString("status")));
        n.setLastActivityAt(dateTime(rs, "last_activity_at"));
        n.setCreatedAt(dateTime(rs, "created_at"));
        return n;
    }

    private static Negotiation map(ResultSet rs) throws SQLException {
        Negotiation n = mapBasic(rs);
        n.setItemTitle(rs.getString("item_title"));
        n.setItemImage(rs.getString("image_path"));
        n.setListingType(enumOf(ListingType.class, rs.getString("listing_type")));
        n.setItemStatus(enumOf(ItemStatus.class, rs.getString("item_status")));
        n.setOwnerId(rs.getInt("owner_id"));
        n.setListPrice(rs.getBigDecimal("list_price"));
        n.setCategoryColor(rs.getString("color_hex"));
        n.setCategoryIcon(rs.getString("icon_key"));
        n.setOwnerName(rs.getString("owner_name"));
        n.setOwnerAvatar(rs.getString("owner_avatar"));
        n.setBuyerName(rs.getString("buyer_name"));
        n.setBuyerAvatar(rs.getString("buyer_avatar"));
        n.setLastMessage(rs.getString("last_message"));
        n.setUnreadCount(rs.getInt("unread"));
        Integer pendingId = nullableInt(rs, "p_offer_id");
        if (pendingId != null) {
            Offer o = new Offer();
            o.setId(pendingId);
            o.setNegotiationId(n.getId());
            o.setMadeBy(rs.getInt("p_made_by"));
            o.setAmount(rs.getBigDecimal("p_amount"));
            o.setStartDate(date(rs, "p_start"));
            o.setEndDate(date(rs, "p_end"));
            o.setExpiresAt(dateTime(rs, "p_expires"));
            o.setCreatedAt(dateTime(rs, "p_created"));
            o.setStatus(OfferStatus.PENDING);
            n.setPendingOffer(o);
        }
        return n;
    }

    /** Every conversation the user takes part in, as buyer or as owner, most recent first. */
    public List<Negotiation> findForUser(int userId) {
        return query(SELECT + "WHERE n.buyer_id = ? OR i.owner_id = ? ORDER BY n.last_activity_at DESC, n.negotiation_id DESC",
                NegotiationDao::map, userId, userId, userId);
    }

    public Optional<Negotiation> findById(int negotiationId, int viewerId) {
        return queryOne(SELECT + "WHERE n.negotiation_id = ?", NegotiationDao::map, viewerId, negotiationId);
    }

    public Optional<Negotiation> findById(Connection connection, int negotiationId) throws SQLException {
        return queryOne(connection, SELECT + "WHERE n.negotiation_id = ?", NegotiationDao::map, 0, negotiationId);
    }

    public Optional<Integer> findId(int itemId, int buyerId) {
        return queryOne("SELECT negotiation_id FROM negotiations WHERE item_id = ? AND buyer_id = ?",
                rs -> rs.getInt(1), itemId, buyerId);
    }

    /** Locks the conversation row so offers inside it are answered one at a time. */
    public Optional<Negotiation> lock(Connection connection, int negotiationId) throws SQLException {
        queryOne(connection, "SELECT negotiation_id FROM negotiations WHERE negotiation_id = ? FOR UPDATE",
                rs -> rs.getInt(1), negotiationId);
        return findById(connection, negotiationId);
    }

    /** Returns the existing conversation for this item and buyer, or creates it. */
    public int getOrCreate(Connection connection, int itemId, int buyerId) throws SQLException {
        String find = "SELECT negotiation_id FROM negotiations WHERE item_id = ? AND buyer_id = ? FOR UPDATE";
        Optional<Integer> existing = queryOne(connection, find, rs -> rs.getInt(1), itemId, buyerId);
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            return insert(connection, "INSERT INTO negotiations (item_id, buyer_id) VALUES (?, ?)", itemId, buyerId);
        } catch (SQLException e) {
            if (e.getErrorCode() != 1062) {
                throw e;
            }
            // created by a parallel request a moment ago (unique key item_id + buyer_id)
            return queryOne(connection, find, rs -> rs.getInt(1), itemId, buyerId).orElseThrow(() -> e);
        }
    }

    public void touch(Connection connection, int negotiationId) throws SQLException {
        update(connection, "UPDATE negotiations SET last_activity_at = NOW() WHERE negotiation_id = ?", negotiationId);
    }

    public void setStatus(Connection connection, int negotiationId, NegotiationStatus status) throws SQLException {
        update(connection, "UPDATE negotiations SET status = ?, last_activity_at = NOW() WHERE negotiation_id = ?",
                status, negotiationId);
    }

    /** Closes the other conversations about an item that has just been sold or removed. */
    public void closeOthers(Connection connection, int itemId, int exceptNegotiationId) throws SQLException {
        update(connection, "UPDATE negotiations SET status = 'CLOSED' WHERE item_id = ? AND negotiation_id <> ? AND status = 'OPEN'",
                itemId, exceptNegotiationId);
    }
}
