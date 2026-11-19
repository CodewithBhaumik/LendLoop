package com.lendloop.dao;

import com.lendloop.model.DateRange;
import com.lendloop.model.DepositStatus;
import com.lendloop.model.ItemStatus;
import com.lendloop.model.ListingType;
import com.lendloop.model.Rental;
import com.lendloop.model.RentalState;
import com.lendloop.model.RentalStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Free loans and paid rentals ({@code rental_transactions}, read through {@code v_rental_details}). */
public class RentalDao extends BaseDao {

    private static final String SELECT =
            "SELECT v.*, "
                    + "EXISTS (SELECT 1 FROM reviews rv WHERE rv.rental_id = v.rental_id AND rv.reviewer_id = v.renter_id) AS renter_reviewed, "
                    + "EXISTS (SELECT 1 FROM reviews rv WHERE rv.rental_id = v.rental_id AND rv.reviewer_id = v.owner_id) AS owner_reviewed, "
                    + "(SELECT COALESCE(SUM(p.amount), 0) FROM payments p WHERE p.rental_id = v.rental_id "
                    + "   AND p.payer_id = v.renter_id AND p.status = 'PENDING') AS amount_due "
                    + "FROM v_rental_details v ";

    private static Rental map(ResultSet rs) throws SQLException {
        Rental r = new Rental();
        r.setId(rs.getInt("rental_id"));
        r.setItemId(rs.getInt("item_id"));
        r.setRenterId(rs.getInt("renter_id"));
        r.setNegotiationId(nullableInt(rs, "negotiation_id"));
        r.setOfferId(nullableInt(rs, "offer_id"));
        r.setKind(enumOf(ListingType.class, rs.getString("kind")));
        r.setStartDate(date(rs, "start_date"));
        r.setEndDate(date(rs, "end_date"));
        r.setRentalCharge(money(rs, "rental_charge"));
        r.setSecurityDeposit(money(rs, "security_deposit"));
        r.setLateFeeDaily(money(rs, "late_fee_daily"));
        r.setLateFeeCharged(money(rs, "late_fee_charged"));
        r.setDepositDeduction(money(rs, "deposit_deduction"));
        r.setDeductionReason(rs.getString("deduction_reason"));
        r.setDepositStatus(enumOf(DepositStatus.class, rs.getString("deposit_status")));
        r.setStatus(enumOf(RentalStatus.class, rs.getString("status")));
        r.setPickedUpAt(dateTime(rs, "picked_up_at"));
        r.setReturnedAt(dateTime(rs, "returned_at"));
        r.setReturnNote(rs.getString("return_note"));
        r.setCancelledBy(nullableInt(rs, "cancelled_by"));
        r.setCancelReason(rs.getString("cancel_reason"));
        r.setCreatedAt(dateTime(rs, "created_at"));
        r.setItemTitle(rs.getString("item_title"));
        r.setImagePath(rs.getString("image_path"));
        r.setItemStatus(enumOf(ItemStatus.class, rs.getString("item_status")));
        r.setCategoryName(rs.getString("category_name"));
        r.setCategoryColor(rs.getString("color_hex"));
        r.setCategoryIcon(rs.getString("icon_key"));
        r.setOwnerId(rs.getInt("owner_id"));
        r.setOwnerName(rs.getString("owner_name"));
        r.setOwnerAvatar(rs.getString("owner_avatar"));
        r.setRenterName(rs.getString("renter_name"));
        r.setRenterAvatar(rs.getString("renter_avatar"));
        r.setOverdue(rs.getBoolean("is_overdue"));
        r.setRenterReviewed(rs.getBoolean("renter_reviewed"));
        r.setOwnerReviewed(rs.getBoolean("owner_reviewed"));
        r.setAmountDue(money(rs, "amount_due"));
        return r;
    }

    public int insert(Connection connection, int itemId, int renterId, Integer negotiationId, Integer offerId, ListingType kind,
                      LocalDate start, LocalDate end, BigDecimal charge, BigDecimal deposit, BigDecimal lateFeeDaily,
                      DepositStatus depositStatus) throws SQLException {
        return insert(connection, "INSERT INTO rental_transactions (item_id, renter_id, negotiation_id, offer_id, kind, start_date, "
                        + "end_date, rental_charge, security_deposit, late_fee_daily, deposit_status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                itemId, renterId, negotiationId, offerId, kind, start, end, charge, deposit, lateFeeDaily, depositStatus);
    }

    public Optional<Rental> findById(int rentalId) {
        return queryOne(SELECT + "WHERE v.rental_id = ?", RentalDao::map, rentalId);
    }

    /** Locks the rental row and returns its current details. */
    public Optional<Rental> lock(Connection connection, int rentalId) throws SQLException {
        Optional<Integer> id = queryOne(connection, "SELECT rental_id FROM rental_transactions WHERE rental_id = ? FOR UPDATE",
                rs -> rs.getInt(1), rentalId);
        if (id.isEmpty()) {
            return Optional.empty();
        }
        return queryOne(connection, SELECT + "WHERE v.rental_id = ?", RentalDao::map, rentalId);
    }

    /** Rentals and loans where the user is the renter or the owner, newest first. */
    public List<Rental> findForUser(int userId) {
        return query(SELECT + "WHERE v.renter_id = ? OR v.owner_id = ? ORDER BY v.created_at DESC, v.rental_id DESC",
                RentalDao::map, userId, userId);
    }

    /** Deals that came out of one conversation, newest first. */
    public List<Rental> findByNegotiation(int negotiationId) {
        return query(SELECT + "WHERE v.negotiation_id = ? ORDER BY v.created_at DESC", RentalDao::map, negotiationId);
    }

    /** Returned rentals whose deposit the owner has not settled for {@code days} days. */
    public List<Rental> findUnsettledDeposits(Connection connection, int days) throws SQLException {
        return query(connection, SELECT + "WHERE v.status = 'RETURNED' AND v.deposit_status = 'HELD' "
                + "AND v.returned_at < NOW() - INTERVAL ? DAY", RentalDao::map, days);
    }

    public List<Rental> findForItem(int itemId) {
        return query(SELECT + "WHERE v.item_id = ? ORDER BY v.start_date DESC", RentalDao::map, itemId);
    }

    /** Admin monitor with optional state and text filters. */
    public List<Rental> findAll(RentalState state, ListingType kind, String text) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (state != null) {
            switch (state) {
                case OVERDUE:
                    sql.append("AND v.is_overdue ");
                    break;
                case ACTIVE:
                    sql.append("AND v.status = 'ACTIVE' AND NOT v.is_overdue ");
                    break;
                default:
                    sql.append("AND v.status = ? ");
                    params.add(state.name());
            }
        }
        if (kind != null) {
            sql.append("AND v.kind = ? ");
            params.add(kind);
        }
        if (text != null && !text.isBlank()) {
            sql.append("AND (v.item_title LIKE ? OR v.owner_name LIKE ? OR v.renter_name LIKE ?) ");
            String p = likePattern(text);
            params.add(p);
            params.add(p);
            params.add(p);
        }
        sql.append("ORDER BY v.created_at DESC");
        return query(sql.toString(), RentalDao::map, params.toArray());
    }

    /** Date ranges already booked (awaiting pickup or active) that have not ended yet. */
    public List<DateRange> findBookedRanges(int itemId) {
        return query("SELECT start_date, end_date FROM rental_transactions WHERE item_id = ? "
                        + "AND status IN ('AWAITING_PICKUP','ACTIVE') AND end_date >= CURDATE() ORDER BY start_date",
                rs -> new DateRange(date(rs, "start_date"), date(rs, "end_date")), itemId);
    }

    /** True when the dates clash with an existing booking (call while holding the item lock). */
    public boolean overlaps(Connection connection, int itemId, LocalDate start, LocalDate end) throws SQLException {
        return queryInt(connection, "SELECT COUNT(*) FROM rental_transactions WHERE item_id = ? "
                        + "AND status IN ('AWAITING_PICKUP','ACTIVE') AND start_date <= ? AND end_date >= ?",
                itemId, end, start) > 0;
    }

    public boolean itemIsOut(Connection connection, int itemId) throws SQLException {
        return queryInt(connection, "SELECT COUNT(*) FROM rental_transactions WHERE item_id = ? AND status = 'ACTIVE'", itemId) > 0;
    }

    /** Open bookings of an item (used when a listing is deleted, paused or removed). */
    public List<Rental> findOpenForItem(Connection connection, int itemId) throws SQLException {
        return query(connection, SELECT + "WHERE v.item_id = ? AND v.status IN ('AWAITING_PICKUP','ACTIVE')",
                RentalDao::map, itemId);
    }

    public void markPickedUp(Connection connection, int rentalId) throws SQLException {
        update(connection, "UPDATE rental_transactions SET status = 'ACTIVE', picked_up_at = NOW() WHERE rental_id = ?", rentalId);
    }

    public void markReturned(Connection connection, int rentalId, String note, BigDecimal lateFee) throws SQLException {
        update(connection, "UPDATE rental_transactions SET status = 'RETURNED', returned_at = GREATEST(NOW(), picked_up_at), "
                + "return_note = ?, late_fee_charged = ? WHERE rental_id = ?", note, lateFee, rentalId);
    }

    public void cancel(Connection connection, int rentalId, Integer cancelledBy, String reason) throws SQLException {
        update(connection, "UPDATE rental_transactions SET status = 'CANCELLED', cancelled_by = ?, cancel_reason = ?, "
                + "deposit_status = IF(deposit_status = 'PENDING', 'NONE', deposit_status) WHERE rental_id = ?",
                cancelledBy, reason, rentalId);
    }

    public void setDepositStatus(Connection connection, int rentalId, DepositStatus status) throws SQLException {
        update(connection, "UPDATE rental_transactions SET deposit_status = ? WHERE rental_id = ?", status, rentalId);
    }

    public void settleDeposit(Connection connection, int rentalId, BigDecimal deduction, String reason, DepositStatus status)
            throws SQLException {
        update(connection, "UPDATE rental_transactions SET deposit_deduction = ?, deduction_reason = ?, deposit_status = ? "
                + "WHERE rental_id = ?", deduction, reason, status, rentalId);
    }

    // ---- reminder job ------------------------------------------------------------------

    public List<Rental> findDueSoonWithoutReminder(Connection connection) throws SQLException {
        return query(connection, SELECT + "JOIN rental_transactions t ON t.rental_id = v.rental_id "
                + "WHERE v.status = 'ACTIVE' AND v.end_date BETWEEN CURDATE() AND CURDATE() + INTERVAL 1 DAY "
                + "AND t.reminder_sent_at IS NULL", RentalDao::map);
    }

    public List<Rental> findOverdueWithoutNotice(Connection connection) throws SQLException {
        return query(connection, SELECT + "JOIN rental_transactions t ON t.rental_id = v.rental_id "
                + "WHERE v.is_overdue AND t.overdue_notified_at IS NULL", RentalDao::map);
    }

    /** Bookings whose whole period passed without a pickup. */
    public List<Rental> findMissedPickups(Connection connection) throws SQLException {
        return query(connection, SELECT + "WHERE v.status = 'AWAITING_PICKUP' AND v.end_date < CURDATE()", RentalDao::map);
    }

    public void markReminderSent(Connection connection, int rentalId) throws SQLException {
        update(connection, "UPDATE rental_transactions SET reminder_sent_at = NOW() WHERE rental_id = ?", rentalId);
    }

    public void markOverdueNotified(Connection connection, int rentalId) throws SQLException {
        update(connection, "UPDATE rental_transactions SET overdue_notified_at = NOW() WHERE rental_id = ?", rentalId);
    }
}
