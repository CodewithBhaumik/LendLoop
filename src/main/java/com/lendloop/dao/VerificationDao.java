package com.lendloop.dao;

import com.lendloop.model.EmailMessage;
import com.lendloop.model.VerificationStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Student verification state ({@code student_verification}) and the e-mail outbox. */
public class VerificationDao extends BaseDao {

    /** Stored verification state of one student. The OTP is only ever stored hashed. */
    public record Record(int userId, VerificationStatus status, String method, String otpHash, String otpSalt,
                         LocalDateTime otpExpiresAt, int otpAttempts, LocalDateTime otpSentAt, LocalDateTime verifiedAt,
                         Integer reviewedBy, String notes) {
    }

    private static Record map(ResultSet rs) throws SQLException {
        return new Record(rs.getInt("user_id"), enumOf(VerificationStatus.class, rs.getString("status")),
                rs.getString("method"), rs.getString("otp_hash"), rs.getString("otp_salt"),
                dateTime(rs, "otp_expires_at"), rs.getInt("otp_attempts"), dateTime(rs, "otp_sent_at"),
                dateTime(rs, "verified_at"), nullableInt(rs, "reviewed_by"), rs.getString("notes"));
    }

    public void insertPending(Connection connection, int userId) throws SQLException {
        insert(connection, "INSERT INTO student_verification (user_id, status) VALUES (?, 'PENDING')", userId);
    }

    public Optional<Record> find(int userId) {
        return queryOne("SELECT * FROM student_verification WHERE user_id = ?", VerificationDao::map, userId);
    }

    public Optional<Record> lock(Connection connection, int userId) throws SQLException {
        return queryOne(connection, "SELECT * FROM student_verification WHERE user_id = ? FOR UPDATE", VerificationDao::map, userId);
    }

    public void storeOtp(Connection connection, int userId, String hash, String salt, LocalDateTime expiresAt) throws SQLException {
        update(connection, "UPDATE student_verification SET otp_hash = ?, otp_salt = ?, otp_expires_at = ?, otp_attempts = 0, "
                + "otp_sent_at = NOW() WHERE user_id = ?", hash, salt, expiresAt, userId);
    }

    public void recordFailedAttempt(Connection connection, int userId) throws SQLException {
        update(connection, "UPDATE student_verification SET otp_attempts = otp_attempts + 1 WHERE user_id = ?", userId);
    }

    public void markVerified(Connection connection, int userId, String method, Integer reviewedBy, String notes) throws SQLException {
        update(connection, "UPDATE student_verification SET status = 'VERIFIED', method = ?, verified_at = NOW(), reviewed_by = ?, "
                + "notes = ?, otp_hash = NULL, otp_salt = NULL, otp_expires_at = NULL WHERE user_id = ?",
                method, reviewedBy, notes, userId);
    }

    public void markRejected(Connection connection, int userId, int adminId, String notes) throws SQLException {
        update(connection, "UPDATE student_verification SET status = 'REJECTED', method = 'ADMIN_MANUAL', reviewed_by = ?, "
                + "notes = ?, verified_at = NULL WHERE user_id = ?", adminId, notes, userId);
    }

    // ---- e-mail outbox -------------------------------------------------------------------

    public int insertEmail(String to, String subject, String body, EmailMessage.Channel channel, EmailMessage.Status status,
                           String error) {
        return insert("INSERT INTO email_outbox (to_address, subject, body, channel, status, error) VALUES (?, ?, ?, ?, ?, ?)",
                to, subject, body, channel, status, error);
    }

    public List<EmailMessage> findEmails(String toAddress, int limit) {
        return query("SELECT * FROM email_outbox WHERE (? IS NULL OR to_address = ?) ORDER BY created_at DESC, email_id DESC LIMIT ?",
                rs -> new EmailMessage(rs.getInt("email_id"), rs.getString("to_address"), rs.getString("subject"),
                        rs.getString("body"), enumOf(EmailMessage.Channel.class, rs.getString("channel")),
                        enumOf(EmailMessage.Status.class, rs.getString("status")), rs.getString("error"),
                        dateTime(rs, "created_at")),
                toAddress, toAddress, limit);
    }
}
