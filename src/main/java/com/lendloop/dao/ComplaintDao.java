package com.lendloop.dao;

import com.lendloop.model.Complaint;
import com.lendloop.model.ComplaintCategory;
import com.lendloop.model.ComplaintStatus;
import com.lendloop.model.DisputeEvidence;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Complaints / dispute cases and their evidence. */
public class ComplaintDao extends BaseDao {

    private static final String SELECT =
            "SELECT c.*, cu.full_name AS complainant_name, ru.full_name AS reported_name, ru.roll_number AS reported_roll, "
                    + "i.title AS item_title, a.full_name AS admin_name, "
                    + "(SELECT COUNT(*) FROM dispute_evidence e WHERE e.complaint_id = c.complaint_id) AS evidence_count "
                    + "FROM complaints c "
                    + "JOIN users cu ON cu.user_id = c.complainant_id "
                    + "LEFT JOIN users ru ON ru.user_id = c.reported_user_id "
                    + "LEFT JOIN items i ON i.item_id = c.item_id "
                    + "LEFT JOIN users a ON a.user_id = c.assigned_admin_id ";

    private static Complaint map(ResultSet rs) throws SQLException {
        return new Complaint(rs.getInt("complaint_id"), rs.getInt("complainant_id"), rs.getString("complainant_name"),
                nullableInt(rs, "reported_user_id"), rs.getString("reported_name"), rs.getString("reported_roll"),
                nullableInt(rs, "item_id"), rs.getString("item_title"), nullableInt(rs, "rental_id"),
                nullableInt(rs, "sale_id"), nullableInt(rs, "negotiation_id"),
                enumOf(ComplaintCategory.class, rs.getString("category")), rs.getString("description"),
                enumOf(ComplaintStatus.class, rs.getString("status")),
                enumOf(ComplaintCategory.Priority.class, rs.getString("priority")),
                enumOf(Complaint.Outcome.class, rs.getString("outcome")), rs.getString("resolution_notes"),
                nullableInt(rs, "assigned_admin_id"), rs.getString("admin_name"), dateTime(rs, "created_at"),
                dateTime(rs, "updated_at"), dateTime(rs, "resolved_at"), rs.getInt("evidence_count"));
    }

    public int insert(Connection connection, int complainantId, Integer reportedUserId, Integer itemId, Integer rentalId,
                      Integer saleId, Integer negotiationId, ComplaintCategory category, String description,
                      ComplaintCategory.Priority priority) throws SQLException {
        return insert(connection, "INSERT INTO complaints (complainant_id, reported_user_id, item_id, rental_id, sale_id, "
                        + "negotiation_id, category, description, priority) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                complainantId, reportedUserId, itemId, rentalId, saleId, negotiationId, category, description, priority);
    }

    public void addEvidence(Connection connection, int complaintId, int uploadedBy, String filePath, String statement)
            throws SQLException {
        insert(connection, "INSERT INTO dispute_evidence (complaint_id, uploaded_by, file_path, statement) VALUES (?, ?, ?, ?)",
                complaintId, uploadedBy, filePath, statement);
    }

    public Optional<Complaint> findById(int complaintId) {
        return queryOne(SELECT + "WHERE c.complaint_id = ?", ComplaintDao::map, complaintId);
    }

    public Optional<Complaint> lock(Connection connection, int complaintId) throws SQLException {
        queryOne(connection, "SELECT complaint_id FROM complaints WHERE complaint_id = ? FOR UPDATE", rs -> rs.getInt(1), complaintId);
        return queryOne(connection, SELECT + "WHERE c.complaint_id = ?", ComplaintDao::map, complaintId);
    }

    /** Admin dispute dashboard, open and high-priority cases first. */
    public List<Complaint> findAll(ComplaintStatus status, ComplaintCategory category, String text, boolean openOnly) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (openOnly) {
            sql.append("AND c.status IN ('OPEN','UNDER_REVIEW','AWAITING_INFO') ");
        }
        if (status != null) {
            sql.append("AND c.status = ? ");
            params.add(status);
        }
        if (category != null) {
            sql.append("AND c.category = ? ");
            params.add(category);
        }
        if (text != null && !text.isBlank()) {
            sql.append("AND (cu.full_name LIKE ? OR ru.full_name LIKE ? OR ru.roll_number LIKE ? OR i.title LIKE ? "
                    + "OR c.description LIKE ?) ");
            String pattern = likePattern(text);
            for (int k = 0; k < 5; k++) {
                params.add(pattern);
            }
        }
        sql.append("ORDER BY c.status IN ('RESOLVED','DISMISSED'), FIELD(c.priority, 'HIGH','MEDIUM','LOW'), c.created_at DESC");
        return query(sql.toString(), ComplaintDao::map, params.toArray());
    }

    /** Cases the student filed. */
    public List<Complaint> findByComplainant(int userId) {
        return query(SELECT + "WHERE c.complainant_id = ? ORDER BY c.created_at DESC", ComplaintDao::map, userId);
    }

    /** Cases about a student (as reported user or owner of a reported listing). */
    public List<Complaint> findAgainst(int userId) {
        return query(SELECT + "WHERE c.reported_user_id = ? OR i.owner_id = ? ORDER BY c.created_at DESC",
                ComplaintDao::map, userId, userId);
    }

    public List<DisputeEvidence> findEvidence(int complaintId) {
        return query("SELECT e.*, u.full_name FROM dispute_evidence e JOIN users u ON u.user_id = e.uploaded_by "
                        + "WHERE e.complaint_id = ? ORDER BY e.created_at, e.evidence_id",
                rs -> new DisputeEvidence(rs.getInt("evidence_id"), rs.getInt("complaint_id"), rs.getInt("uploaded_by"),
                        rs.getString("full_name"), rs.getString("file_path"), rs.getString("statement"),
                        dateTime(rs, "created_at")), complaintId);
    }

    public void updateStatus(Connection connection, int complaintId, ComplaintStatus status, Integer adminId) throws SQLException {
        update(connection, "UPDATE complaints SET status = ?, assigned_admin_id = COALESCE(?, assigned_admin_id) "
                + "WHERE complaint_id = ?", status, adminId, complaintId);
    }

    public void close(Connection connection, int complaintId, ComplaintStatus status, Complaint.Outcome outcome, String notes,
                      int adminId) throws SQLException {
        update(connection, "UPDATE complaints SET status = ?, outcome = ?, resolution_notes = ?, assigned_admin_id = ?, "
                + "resolved_at = NOW() WHERE complaint_id = ?", status, outcome, notes, adminId, complaintId);
    }

    /** True when the student already has an open case about the same listing or person. */
    public boolean hasOpenDuplicate(int complainantId, Integer reportedUserId, Integer itemId) {
        return queryInt("SELECT COUNT(*) FROM complaints WHERE complainant_id = ? AND status IN ('OPEN','UNDER_REVIEW','AWAITING_INFO') "
                        + "AND (reported_user_id <=> ?) AND (item_id <=> ?)",
                complainantId, reportedUserId, itemId) > 0;
    }

    public int countOpen() {
        return queryInt("SELECT COUNT(*) FROM complaints WHERE status IN ('OPEN','UNDER_REVIEW','AWAITING_INFO')");
    }
}
