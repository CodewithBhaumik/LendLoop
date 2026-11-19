package com.lendloop.dao;

import com.lendloop.model.AvailabilityBlock;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Owner-blocked dates ({@code item_availability}). */
public class AvailabilityDao extends BaseDao {

    private static AvailabilityBlock map(java.sql.ResultSet rs) throws SQLException {
        return new AvailabilityBlock(rs.getInt("block_id"), rs.getInt("item_id"), date(rs, "start_date"),
                date(rs, "end_date"), rs.getString("reason"));
    }

    /** Blocks that have not ended yet. */
    public List<AvailabilityBlock> findUpcoming(int itemId) {
        return query("SELECT * FROM item_availability WHERE item_id = ? AND end_date >= CURDATE() ORDER BY start_date",
                AvailabilityDao::map, itemId);
    }

    public int insert(int itemId, LocalDate start, LocalDate end, String reason) {
        return insert("INSERT INTO item_availability (item_id, start_date, end_date, reason) VALUES (?, ?, ?, ?)",
                itemId, start, end, reason);
    }

    public int delete(int blockId, int itemId) {
        return update("DELETE FROM item_availability WHERE block_id = ? AND item_id = ?", blockId, itemId);
    }

    public boolean overlaps(Connection connection, int itemId, LocalDate start, LocalDate end) throws SQLException {
        return queryInt(connection, "SELECT COUNT(*) FROM item_availability WHERE item_id = ? AND start_date <= ? AND end_date >= ?",
                itemId, end, start) > 0;
    }
}
