package com.lendloop.dao;

import com.lendloop.model.Category;

import java.util.List;

/** Read-only access to the {@code categories} table. */
public class CategoryDao extends BaseDao {

    /** All categories with the number of items currently available in each. */
    public List<Category> findAll() {
        return query("SELECT c.*, (SELECT COUNT(*) FROM items i JOIN users u ON u.user_id = i.owner_id "
                        + "  WHERE i.category_id = c.category_id AND i.status = 'AVAILABLE' AND u.status = 'ACTIVE') AS item_count "
                        + "FROM categories c ORDER BY c.sort_order, c.name",
                rs -> {
                    Category c = new Category();
                    c.setId(rs.getInt("category_id"));
                    c.setName(rs.getString("name"));
                    c.setDescription(rs.getString("description"));
                    c.setIconKey(rs.getString("icon_key"));
                    c.setColorHex(rs.getString("color_hex"));
                    c.setItemCount(rs.getInt("item_count"));
                    return c;
                });
    }
}
