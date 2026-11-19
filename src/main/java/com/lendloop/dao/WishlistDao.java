package com.lendloop.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Saved items ({@code wishlists}) and browsing history ({@code item_views}). */
public class WishlistDao extends BaseDao {

    public void add(int userId, int itemId) {
        update("INSERT IGNORE INTO wishlists (user_id, item_id) VALUES (?, ?)", userId, itemId);
    }

    public void remove(int userId, int itemId) {
        update("DELETE FROM wishlists WHERE user_id = ? AND item_id = ?", userId, itemId);
    }

    public boolean isSaved(int userId, int itemId) {
        return queryInt("SELECT COUNT(*) FROM wishlists WHERE user_id = ? AND item_id = ?", userId, itemId) > 0;
    }

    /** Students who saved the item (for price-drop alerts). */
    public List<Integer> findSaverIds(Connection connection, int itemId) throws SQLException {
        return query(connection, "SELECT user_id FROM wishlists WHERE item_id = ?", rs -> rs.getInt(1), itemId);
    }

    /** Records a view, at most once per user and item every 30 minutes. */
    public void recordView(int userId, int itemId) {
        update("INSERT INTO item_views (user_id, item_id) SELECT ?, ? FROM DUAL WHERE NOT EXISTS ("
                + "SELECT 1 FROM item_views WHERE user_id = ? AND item_id = ? AND viewed_at > NOW() - INTERVAL 30 MINUTE)",
                userId, itemId, userId, itemId);
    }

    public void clearHistory(int userId) {
        update("DELETE FROM item_views WHERE user_id = ?", userId);
    }
}
