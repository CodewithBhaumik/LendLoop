package com.lendloop.dao;

import com.lendloop.model.ItemStatus;
import com.lendloop.model.PaymentStatus;
import com.lendloop.model.Sale;
import com.lendloop.model.SaleStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Agreed sales ({@code sale_transactions}, read through {@code v_sale_details}). */
public class SaleDao extends BaseDao {

    private static final String SELECT =
            "SELECT v.*, "
                    + "(SELECT p.status FROM payments p WHERE p.sale_id = v.sale_id AND p.purpose = 'SALE_PRICE' "
                    + "   ORDER BY p.payment_id DESC LIMIT 1) AS payment_status, "
                    + "EXISTS (SELECT 1 FROM reviews rv WHERE rv.sale_id = v.sale_id AND rv.reviewer_id = v.buyer_id) AS buyer_reviewed, "
                    + "EXISTS (SELECT 1 FROM reviews rv WHERE rv.sale_id = v.sale_id AND rv.reviewer_id = v.seller_id) AS seller_reviewed "
                    + "FROM v_sale_details v ";

    private static Sale map(ResultSet rs) throws SQLException {
        Sale s = new Sale();
        s.setId(rs.getInt("sale_id"));
        s.setItemId(rs.getInt("item_id"));
        s.setBuyerId(rs.getInt("buyer_id"));
        s.setNegotiationId(nullableInt(rs, "negotiation_id"));
        s.setOfferId(nullableInt(rs, "offer_id"));
        s.setListedPrice(money(rs, "listed_price"));
        s.setAgreedPrice(money(rs, "agreed_price"));
        s.setStatus(enumOf(SaleStatus.class, rs.getString("status")));
        s.setHandedOverAt(dateTime(rs, "handed_over_at"));
        s.setCancelledBy(nullableInt(rs, "cancelled_by"));
        s.setCancelReason(rs.getString("cancel_reason"));
        s.setCreatedAt(dateTime(rs, "created_at"));
        s.setItemTitle(rs.getString("item_title"));
        s.setImagePath(rs.getString("image_path"));
        s.setItemStatus(enumOf(ItemStatus.class, rs.getString("item_status")));
        s.setCategoryName(rs.getString("category_name"));
        s.setCategoryColor(rs.getString("color_hex"));
        s.setCategoryIcon(rs.getString("icon_key"));
        s.setSellerId(rs.getInt("seller_id"));
        s.setSellerName(rs.getString("seller_name"));
        s.setSellerAvatar(rs.getString("seller_avatar"));
        s.setBuyerName(rs.getString("buyer_name"));
        s.setBuyerAvatar(rs.getString("buyer_avatar"));
        s.setPaymentStatus(enumOf(PaymentStatus.class, rs.getString("payment_status")));
        s.setBuyerReviewed(rs.getBoolean("buyer_reviewed"));
        s.setSellerReviewed(rs.getBoolean("seller_reviewed"));
        return s;
    }

    public int insert(Connection connection, int itemId, int buyerId, Integer negotiationId, Integer offerId,
                      BigDecimal listedPrice, BigDecimal agreedPrice) throws SQLException {
        return insert(connection, "INSERT INTO sale_transactions (item_id, buyer_id, negotiation_id, offer_id, listed_price, agreed_price) "
                + "VALUES (?, ?, ?, ?, ?, ?)", itemId, buyerId, negotiationId, offerId, listedPrice, agreedPrice);
    }

    public Optional<Sale> findById(int saleId) {
        return queryOne(SELECT + "WHERE v.sale_id = ?", SaleDao::map, saleId);
    }

    public Optional<Sale> lock(Connection connection, int saleId) throws SQLException {
        Optional<Integer> id = queryOne(connection, "SELECT sale_id FROM sale_transactions WHERE sale_id = ? FOR UPDATE",
                rs -> rs.getInt(1), saleId);
        if (id.isEmpty()) {
            return Optional.empty();
        }
        return queryOne(connection, SELECT + "WHERE v.sale_id = ?", SaleDao::map, saleId);
    }

    public List<Sale> findForUser(int userId) {
        return query(SELECT + "WHERE v.buyer_id = ? OR v.seller_id = ? ORDER BY v.created_at DESC, v.sale_id DESC",
                SaleDao::map, userId, userId);
    }

    public List<Sale> findByNegotiation(int negotiationId) {
        return query(SELECT + "WHERE v.negotiation_id = ? ORDER BY v.created_at DESC", SaleDao::map, negotiationId);
    }

    /** The non-cancelled sale of an item, if any (call while holding the item lock). */
    public Optional<Sale> findOpenForItem(Connection connection, int itemId) throws SQLException {
        return queryOne(connection, SELECT + "WHERE v.item_id = ? AND v.status <> 'CANCELLED'", SaleDao::map, itemId);
    }

    public List<Sale> findAll(SaleStatus status, String text) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (status != null) {
            sql.append("AND v.status = ? ");
            params.add(status);
        }
        if (text != null && !text.isBlank()) {
            sql.append("AND (v.item_title LIKE ? OR v.seller_name LIKE ? OR v.buyer_name LIKE ?) ");
            String p = likePattern(text);
            params.add(p);
            params.add(p);
            params.add(p);
        }
        sql.append("ORDER BY v.created_at DESC");
        return query(sql.toString(), SaleDao::map, params.toArray());
    }

    public void complete(Connection connection, int saleId) throws SQLException {
        update(connection, "UPDATE sale_transactions SET status = 'COMPLETED', handed_over_at = NOW() WHERE sale_id = ?", saleId);
    }

    public void cancel(Connection connection, int saleId, Integer cancelledBy, String reason) throws SQLException {
        update(connection, "UPDATE sale_transactions SET status = 'CANCELLED', cancelled_by = ?, cancel_reason = ? WHERE sale_id = ?",
                cancelledBy, reason, saleId);
    }
}
