package com.lendloop.dao;

import com.lendloop.model.Offer;
import com.lendloop.model.OfferStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Data access for {@code offers} (offers and counter-offers inside a negotiation). */
public class OfferDao extends BaseDao {

    private static final String SELECT =
            "SELECT o.*, u.full_name AS made_by_name FROM offers o JOIN users u ON u.user_id = o.made_by ";

    private static Offer map(ResultSet rs) throws SQLException {
        Offer o = new Offer();
        o.setId(rs.getInt("offer_id"));
        o.setNegotiationId(rs.getInt("negotiation_id"));
        o.setMadeBy(rs.getInt("made_by"));
        o.setMadeByName(rs.getString("made_by_name"));
        o.setAmount(money(rs, "amount"));
        o.setStartDate(date(rs, "start_date"));
        o.setEndDate(date(rs, "end_date"));
        o.setMessage(rs.getString("message"));
        o.setStatus(enumOf(OfferStatus.class, rs.getString("status")));
        o.setParentOfferId(nullableInt(rs, "parent_offer_id"));
        o.setExpiresAt(dateTime(rs, "expires_at"));
        o.setRespondedAt(dateTime(rs, "responded_at"));
        o.setCreatedAt(dateTime(rs, "created_at"));
        return o;
    }

    /**
     * A pending offer on an item, with the people involved, used to cancel offers that
     * conflict with a deal that was just agreed.
     */
    public record PendingOffer(int offerId, int negotiationId, int madeBy, int buyerId, int ownerId,
                               LocalDate startDate, LocalDate endDate, String itemTitle) {
        /** The person the offer was sent to. */
        public int recipient() {
            return madeBy == buyerId ? ownerId : buyerId;
        }
    }

    private static PendingOffer mapPending(ResultSet rs) throws SQLException {
        return new PendingOffer(rs.getInt("offer_id"), rs.getInt("negotiation_id"), rs.getInt("made_by"),
                rs.getInt("buyer_id"), rs.getInt("owner_id"), date(rs, "start_date"), date(rs, "end_date"),
                rs.getString("title"));
    }

    private static final String PENDING_SELECT =
            "SELECT o.offer_id, o.negotiation_id, o.made_by, o.start_date, o.end_date, n.buyer_id, i.owner_id, i.title "
                    + "FROM offers o JOIN negotiations n ON n.negotiation_id = o.negotiation_id "
                    + "JOIN items i ON i.item_id = n.item_id ";

    public int insert(Connection connection, int negotiationId, int madeBy, BigDecimal amount, LocalDate start, LocalDate end,
                      String message, Integer parentOfferId, LocalDateTime expiresAt) throws SQLException {
        return insert(connection, "INSERT INTO offers (negotiation_id, made_by, amount, start_date, end_date, message, "
                        + "parent_offer_id, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                negotiationId, madeBy, amount, start, end, message, parentOfferId, expiresAt);
    }

    /** The full offer history of a conversation, oldest first. */
    public List<Offer> findByNegotiation(int negotiationId) {
        return query(SELECT + "WHERE o.negotiation_id = ? ORDER BY o.created_at, o.offer_id", OfferDao::map, negotiationId);
    }

    public Optional<Offer> findById(int offerId) {
        return queryOne(SELECT + "WHERE o.offer_id = ?", OfferDao::map, offerId);
    }

    public Optional<Offer> lock(Connection connection, int offerId) throws SQLException {
        return queryOne(connection, SELECT + "WHERE o.offer_id = ? FOR UPDATE", OfferDao::map, offerId);
    }

    /** Pending offers of one conversation (normally at most one), locked. */
    public List<Offer> lockPending(Connection connection, int negotiationId) throws SQLException {
        return query(connection, SELECT + "WHERE o.negotiation_id = ? AND o.status = 'PENDING' FOR UPDATE",
                OfferDao::map, negotiationId);
    }

    public void setStatus(Connection connection, int offerId, OfferStatus status) throws SQLException {
        update(connection, "UPDATE offers SET status = ?, responded_at = NOW() WHERE offer_id = ?", status, offerId);
    }

    /** Pending offers on an item in other conversations (call while holding the item lock). */
    public List<PendingOffer> findPendingForItem(Connection connection, int itemId, int exceptNegotiationId) throws SQLException {
        return query(connection, PENDING_SELECT + "WHERE n.item_id = ? AND o.status = 'PENDING' AND o.negotiation_id <> ?",
                OfferDao::mapPending, itemId, exceptNegotiationId);
    }

    /** Pending offers that ran out of time, locked for the expiry job. */
    public List<PendingOffer> lockExpired(Connection connection) throws SQLException {
        return query(connection, PENDING_SELECT + "WHERE o.status = 'PENDING' AND o.expires_at <= NOW() FOR UPDATE",
                OfferDao::mapPending);
    }

    /** Pending offers waiting for this user's answer. */
    public int countToAnswer(int userId) {
        return queryInt("SELECT COUNT(*) FROM offers o JOIN negotiations n ON n.negotiation_id = o.negotiation_id "
                        + "JOIN items i ON i.item_id = n.item_id WHERE o.status = 'PENDING' AND o.made_by <> ? "
                        + "AND (n.buyer_id = ? OR i.owner_id = ?) AND o.expires_at > NOW()",
                userId, userId, userId);
    }
}
