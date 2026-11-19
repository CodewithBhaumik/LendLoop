package com.lendloop.dao;

import com.lendloop.model.AdminAction;
import com.lendloop.model.AdminActionType;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The admin audit log. This DAO deliberately has no update or delete method: entries are
 * append-only (database/audit_triggers.sql can additionally enforce that in MySQL).
 */
public class AdminActionDao extends BaseDao {

    private static final String SELECT =
            "SELECT a.*, ad.full_name AS admin_name, t.full_name AS target_name, i.title AS item_title "
                    + "FROM admin_actions a "
                    + "JOIN users ad ON ad.user_id = a.admin_id "
                    + "LEFT JOIN users t ON t.user_id = a.target_user_id "
                    + "LEFT JOIN items i ON i.item_id = a.item_id ";

    private static AdminAction map(ResultSet rs) throws SQLException {
        return new AdminAction(rs.getInt("action_id"), rs.getInt("admin_id"), rs.getString("admin_name"),
                nullableInt(rs, "target_user_id"), rs.getString("target_name"), nullableInt(rs, "item_id"),
                rs.getString("item_title"), nullableInt(rs, "complaint_id"),
                enumOf(AdminActionType.class, rs.getString("action")), rs.getString("reason"), rs.getString("details"),
                dateTime(rs, "created_at"));
    }

    public int insert(Connection connection, int adminId, Integer targetUserId, Integer itemId, Integer complaintId,
                      AdminActionType action, String reason, String details) throws SQLException {
        return insert(connection, "INSERT INTO admin_actions (admin_id, target_user_id, item_id, complaint_id, action, reason, details) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", adminId, targetUserId, itemId, complaintId, action, reason, details);
    }

    public List<AdminAction> findAll(String text, AdminActionType action, int limit) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (action != null) {
            sql.append("AND a.action = ? ");
            params.add(action);
        }
        if (text != null && !text.isBlank()) {
            sql.append("AND (ad.full_name LIKE ? OR t.full_name LIKE ? OR i.title LIKE ? OR a.reason LIKE ?) ");
            String pattern = likePattern(text);
            for (int k = 0; k < 4; k++) {
                params.add(pattern);
            }
        }
        sql.append("ORDER BY a.created_at DESC, a.action_id DESC LIMIT ?");
        params.add(limit);
        return query(sql.toString(), AdminActionDao::map, params.toArray());
    }

    public List<AdminAction> findForUser(int userId) {
        return query(SELECT + "WHERE a.target_user_id = ? ORDER BY a.created_at DESC, a.action_id DESC", AdminActionDao::map, userId);
    }

    public List<AdminAction> findForComplaint(int complaintId) {
        return query(SELECT + "WHERE a.complaint_id = ? ORDER BY a.created_at, a.action_id", AdminActionDao::map, complaintId);
    }

    /** Latest decision per user, for the Trust &amp; Safety table. */
    public Map<Integer, AdminAction> findLatestPerUser() {
        Map<Integer, AdminAction> result = new HashMap<>();
        for (AdminAction a : query(SELECT + "WHERE a.action_id IN (SELECT MAX(action_id) FROM admin_actions "
                + "WHERE target_user_id IS NOT NULL GROUP BY target_user_id)", AdminActionDao::map)) {
            result.put(a.targetUserId(), a);
        }
        return result;
    }
}
