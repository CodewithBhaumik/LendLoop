package com.lendloop.dao;

import com.lendloop.model.Role;
import com.lendloop.model.TrustCategory;
import com.lendloop.model.User;
import com.lendloop.model.UserStatus;
import com.lendloop.model.VerificationStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access for the {@code users} table. */
public class UserDao extends BaseDao {

    private static final String SELECT =
            "SELECT u.*, d.code AS dept_code, d.name AS dept_name, l.name AS hostel_name, "
                    + "COALESCE(v.status, 'PENDING') AS verification_status "
                    + "FROM users u "
                    + "LEFT JOIN departments d ON d.department_id = u.department_id "
                    + "LEFT JOIN campus_locations l ON l.location_id = u.hostel_location_id "
                    + "LEFT JOIN student_verification v ON v.user_id = u.user_id ";

    static User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("user_id"));
        u.setRollNumber(rs.getString("roll_number"));
        u.setFullName(rs.getString("full_name"));
        u.setEmail(rs.getString("email"));
        u.setPhone(rs.getString("phone"));
        u.setDepartmentId(nullableInt(rs, "department_id"));
        u.setDepartmentCode(rs.getString("dept_code"));
        u.setDepartmentName(rs.getString("dept_name"));
        u.setYearOfStudy(nullableInt(rs, "year_of_study"));
        u.setHostelLocationId(nullableInt(rs, "hostel_location_id"));
        u.setHostelName(rs.getString("hostel_name"));
        u.setBio(rs.getString("bio"));
        u.setAvatarPath(rs.getString("avatar_path"));
        u.setRole(enumOf(Role.class, rs.getString("role")));
        u.setStatus(enumOf(UserStatus.class, rs.getString("status")));
        u.setTrustCategory(enumOf(TrustCategory.class, rs.getString("trust_category")));
        u.setEmailVerified(rs.getBoolean("email_verified"));
        u.setVerificationStatus(enumOf(VerificationStatus.class, rs.getString("verification_status")));
        u.setListingRestrictedUntil(dateTime(rs, "listing_restricted_until"));
        u.setTradingRestrictedUntil(dateTime(rs, "trading_restricted_until"));
        u.setDemo(rs.getBoolean("is_demo"));
        u.setCreatedAt(dateTime(rs, "created_at"));
        u.setLastLoginAt(dateTime(rs, "last_login_at"));
        return u;
    }

    /** Looks a user up by e-mail or roll number, including the password hash (authentication only). */
    public Optional<User> findForLogin(String emailOrRoll) {
        return queryOne(SELECT + "WHERE u.email = ? OR u.roll_number = ?", rs -> {
            User u = map(rs);
            u.setPasswordHash(rs.getString("password_hash"));
            return u;
        }, emailOrRoll, emailOrRoll);
    }

    public Optional<String> findPasswordHash(int userId) {
        return queryOne("SELECT password_hash FROM users WHERE user_id = ?", rs -> rs.getString(1), userId);
    }

    public Optional<User> findById(int id) {
        return queryOne(SELECT + "WHERE u.user_id = ?", UserDao::map, id);
    }

    public Optional<User> findById(Connection connection, int id) throws SQLException {
        return queryOne(connection, SELECT + "WHERE u.user_id = ?", UserDao::map, id);
    }

    public Optional<User> lock(Connection connection, int id) throws SQLException {
        queryOne(connection, "SELECT user_id FROM users WHERE user_id = ? FOR UPDATE", rs -> rs.getInt(1), id);
        return findById(connection, id);
    }

    public boolean emailExists(String email) {
        return queryInt("SELECT COUNT(*) FROM users WHERE email = ?", email) > 0;
    }

    public boolean rollNumberExists(String rollNumber) {
        return queryInt("SELECT COUNT(*) FROM users WHERE roll_number = ?", rollNumber) > 0;
    }

    public int insert(Connection connection, User u) throws SQLException {
        return insert(connection, "INSERT INTO users (roll_number, full_name, email, password_hash, phone, department_id, "
                        + "year_of_study, hostel_location_id, role, status, email_verified) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                u.getRollNumber(), u.getFullName(), u.getEmail(), u.getPasswordHash(), u.getPhone(), u.getDepartmentId(),
                u.getYearOfStudy(), u.getHostelLocationId(), u.getRole(), u.getStatus(), u.isEmailVerified());
    }

    public void updateProfile(User u) {
        update("UPDATE users SET full_name = ?, department_id = ?, year_of_study = ?, phone = ?, hostel_location_id = ?, bio = ? "
                        + "WHERE user_id = ?",
                u.getFullName(), u.getDepartmentId(), u.getYearOfStudy(), u.getPhone(), u.getHostelLocationId(), u.getBio(),
                u.getId());
    }

    public void updateAvatar(int userId, String avatarPath) {
        update("UPDATE users SET avatar_path = ? WHERE user_id = ?", avatarPath, userId);
    }

    public void updatePassword(int userId, String passwordHash) {
        update("UPDATE users SET password_hash = ? WHERE user_id = ?", passwordHash, userId);
    }

    public void touchLastLogin(int userId) {
        update("UPDATE users SET last_login_at = NOW() WHERE user_id = ?", userId);
    }

    public void updateStatus(Connection connection, int userId, UserStatus status) throws SQLException {
        update(connection, "UPDATE users SET status = ? WHERE user_id = ?", status, userId);
    }

    public void updateRole(Connection connection, int userId, Role role) throws SQLException {
        update(connection, "UPDATE users SET role = ? WHERE user_id = ?", role, userId);
    }

    public void setEmailVerified(Connection connection, int userId, boolean verified) throws SQLException {
        update(connection, "UPDATE users SET email_verified = ? WHERE user_id = ?", verified, userId);
    }

    public void updateTrustCategory(Connection connection, int userId, TrustCategory category) throws SQLException {
        update(connection, "UPDATE users SET trust_category = ? WHERE user_id = ?", category, userId);
    }

    public void setListingRestriction(Connection connection, int userId, LocalDateTime until) throws SQLException {
        update(connection, "UPDATE users SET listing_restricted_until = ? WHERE user_id = ?", until, userId);
    }

    public void setTradingRestriction(Connection connection, int userId, LocalDateTime until) throws SQLException {
        update(connection, "UPDATE users SET trading_restricted_until = ? WHERE user_id = ?", until, userId);
    }

    public List<Integer> findAdminIds() {
        return query("SELECT user_id FROM users WHERE role = 'ADMIN' AND status = 'ACTIVE'", rs -> rs.getInt(1));
    }

    public List<Integer> findAdminIds(Connection connection) throws SQLException {
        return query(connection, "SELECT user_id FROM users WHERE role = 'ADMIN' AND status = 'ACTIVE'", rs -> rs.getInt(1));
    }

    /**
     * Admin directory with reputation, activity and Trust &amp; Safety numbers.
     *
     * @param text         matches name, e-mail or roll number
     * @param verification optional verification filter
     */
    public List<User> findAllWithStats(String text, Role role, UserStatus status, VerificationStatus verification,
                                       TrustCategory trust) {
        StringBuilder sql = new StringBuilder(
                "SELECT u.*, d.code AS dept_code, d.name AS dept_name, l.name AS hostel_name, "
                        + "COALESCE(v.status, 'PENDING') AS verification_status, "
                        + "COALESCE(rep.avg_rating, 0) AS avg_rating, COALESCE(rep.review_count, 0) AS review_count, "
                        + "(SELECT COUNT(*) FROM items i WHERE i.owner_id = u.user_id AND i.status IN ('AVAILABLE','PAUSED','RESERVED')) AS item_count, "
                        + "(SELECT COUNT(*) FROM rental_transactions t JOIN items ti ON ti.item_id = t.item_id "
                        + "   WHERE (t.renter_id = u.user_id OR ti.owner_id = u.user_id) AND t.status IN ('ACTIVE','RETURNED')) "
                        + " + (SELECT COUNT(*) FROM sale_transactions s JOIN items si ON si.item_id = s.item_id "
                        + "   WHERE (s.buyer_id = u.user_id OR si.owner_id = u.user_id) AND s.status = 'COMPLETED') AS deal_count, "
                        + "LEAST(100, (SELECT COALESCE(SUM(f.points), 0) FROM risk_flags f "
                        + "   WHERE f.user_id = u.user_id AND f.status IN ('OPEN','REVIEWED'))) AS risk_score, "
                        + "(SELECT COUNT(*) FROM complaints c WHERE c.reported_user_id = u.user_id "
                        + "   AND c.status IN ('OPEN','UNDER_REVIEW','AWAITING_INFO')) AS open_complaints "
                        + "FROM users u "
                        + "LEFT JOIN departments d ON d.department_id = u.department_id "
                        + "LEFT JOIN campus_locations l ON l.location_id = u.hostel_location_id "
                        + "LEFT JOIN student_verification v ON v.user_id = u.user_id "
                        + "LEFT JOIN v_user_reputation rep ON rep.user_id = u.user_id WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            sql.append("AND (u.full_name LIKE ? OR u.email LIKE ? OR u.roll_number LIKE ?) ");
            String pattern = likePattern(text);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (role != null) {
            sql.append("AND u.role = ? ");
            params.add(role);
        }
        if (status != null) {
            sql.append("AND u.status = ? ");
            params.add(status);
        }
        if (verification != null) {
            sql.append("AND u.role = 'STUDENT' AND COALESCE(v.status, 'PENDING') = ? ");
            params.add(verification);
        }
        if (trust != null) {
            sql.append("AND u.trust_category = ? ");
            params.add(trust);
        }
        sql.append("ORDER BY u.role DESC, u.full_name");
        return query(sql.toString(), rs -> {
            User u = map(rs);
            u.setAvgRating(rs.getDouble("avg_rating"));
            u.setReviewCount(rs.getInt("review_count"));
            u.setItemCount(rs.getInt("item_count"));
            u.setDealCount(rs.getInt("deal_count"));
            u.setRiskScore(rs.getInt("risk_score"));
            u.setOpenComplaints(rs.getInt("open_complaints"));
            return u;
        }, params.toArray());
    }

    /** Public profile numbers for one student (rating, live listings, completed deals). */
    public Optional<User> findPublicProfile(int userId) {
        return queryOne(SELECT.replace("SELECT u.*,", "SELECT u.*, COALESCE(rep.avg_rating, 0) AS avg_rating, "
                        + "COALESCE(rep.review_count, 0) AS review_count, "
                        + "(SELECT COUNT(*) FROM items i WHERE i.owner_id = u.user_id AND i.status = 'AVAILABLE') AS item_count,")
                        + "LEFT JOIN v_user_reputation rep ON rep.user_id = u.user_id WHERE u.user_id = ?",
                rs -> {
                    User u = map(rs);
                    u.setAvgRating(rs.getDouble("avg_rating"));
                    u.setReviewCount(rs.getInt("review_count"));
                    u.setItemCount(rs.getInt("item_count"));
                    return u;
                }, userId);
    }

    /** Most active owners (completed deals as lender or seller), for the admin leaderboard. */
    public List<User> findTopOwners(int limit) {
        return query("SELECT u.*, d.code AS dept_code, d.name AS dept_name, l.name AS hostel_name, "
                        + "COALESCE(v.status, 'PENDING') AS verification_status, x.deals AS deal_count, "
                        + "COALESCE(rep.avg_rating, 0) AS avg_rating, COALESCE(rep.review_count, 0) AS review_count "
                        + "FROM (SELECT owner_id, SUM(n) AS deals FROM ("
                        + "   SELECT i.owner_id, COUNT(*) AS n FROM rental_transactions t JOIN items i ON i.item_id = t.item_id "
                        + "   WHERE t.status IN ('ACTIVE','RETURNED') GROUP BY i.owner_id "
                        + "   UNION ALL SELECT i.owner_id, COUNT(*) FROM sale_transactions s JOIN items i ON i.item_id = s.item_id "
                        + "   WHERE s.status = 'COMPLETED' GROUP BY i.owner_id) y GROUP BY owner_id) x "
                        + "JOIN users u ON u.user_id = x.owner_id "
                        + "LEFT JOIN departments d ON d.department_id = u.department_id "
                        + "LEFT JOIN campus_locations l ON l.location_id = u.hostel_location_id "
                        + "LEFT JOIN student_verification v ON v.user_id = u.user_id "
                        + "LEFT JOIN v_user_reputation rep ON rep.user_id = u.user_id "
                        + "ORDER BY x.deals DESC, avg_rating DESC LIMIT ?",
                rs -> {
                    User u = map(rs);
                    u.setDealCount(rs.getInt("deal_count"));
                    u.setAvgRating(rs.getDouble("avg_rating"));
                    u.setReviewCount(rs.getInt("review_count"));
                    return u;
                }, limit);
    }
}
